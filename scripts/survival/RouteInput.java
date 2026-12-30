package review;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.inventory.GuiInventory;
import cpw.mods.fml.client.FMLClientHandler;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.pathfinding.PathEntity;
import net.minecraft.entity.passive.EntityAnimal;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe;
import com.github.limingzxc.mitenewera.crafting.EarlyRecipes;
import com.github.limingzxc.mitenewera.crafting.ToolBench;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraft.world.*;
import org.lwjgl.input.Mouse;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.crafting.TimedCrafting;

/**
 * External client-side input recorder. Never registered in the product. No server calls, world edits,
 * inventory writes, packet construction, cheats, teleportation, artificial items, time or random control.
 * A script uses the client's movement keys, normal game controller and inventory screens.
 */
@Mod(modid="routeinput",name="Route Input Recorder",version="1",acceptableRemoteVersions="*")
public final class RouteInput {
    private Minecraft mc;
    private EntityClientPlayerMP p;
    private World world;
    private Path stage;
    private PrintWriter log;
    private String role;
    private int port;
    private boolean joined, launched, idle, done;
    private int clock, tick, consumed, waiting, inactive, menuTicks;
    private String[] command;
    private int elapsed;
    private String lastSnapshot="";
    private String shot;
    private int lastReport;
    private final Deque<String> next=new ArrayDeque<>();

    @Mod.EventHandler public void setup(FMLInitializationEvent event) throws IOException {
        List<String> setup=Files.readAllLines(Paths.get("route.txt"),StandardCharsets.UTF_8);
        role=setup.get(0);
        port=Integer.parseInt(setup.get(1));
        stage=Paths.get(setup.get(2));
        log=new PrintWriter(Files.newBufferedWriter(stage.resolve("events.log"),StandardCharsets.UTF_8),true);
        mc=Minecraft.getMinecraft();
        FMLCommonHandler.instance().bus().register(this);
    }

    private void event(String message) {
        log.println(tick+" "+(world==null?"-":world.getTotalWorldTime())+" "+message);
    }
    private void launch(){
        launched=true;
        if(role.equals("solo")) {
            boolean reload=new File(mc.mcDataDir,"saves/Route/level.dat").isFile();
            long seed=new Random().nextLong();
            event(reload?"REOPEN Route":"CREATE random DEFAULT survival structures=true commands=false bonus=false seed="+seed);
            mc.launchIntegratedServer("Route","Route",reload?null:
                new WorldSettings(seed,WorldSettings.GameType.SURVIVAL,true,false,WorldType.DEFAULT));
        } else {
            event("JOIN loopback "+role);
            FMLClientHandler.instance().setupServerList();
            FMLClientHandler.instance().connectToServer(mc.currentScreen,
                new net.minecraft.client.multiplayer.ServerData("Local survival","127.0.0.1:"+port));
        }
    }

    private void leave(){
        done=true;
        if(world!=null) {
            event("DISCONNECT "+snapshot());
            mc.theWorld.sendQuittingDisconnectingPacket();
            mc.loadWorld(null);
            mc.displayGuiScreen(new GuiMainMenu());
        }
        mc.shutdown();
        log.close();
    }
    private boolean paused(){return mc.currentScreen instanceof GuiIngameMenu;}
    private void load() throws IOException {
        List<String> lines=Files.readAllLines(Paths.get("actions.txt"),StandardCharsets.UTF_8);
        while(consumed<lines.size()) {
            String line=lines.get(consumed++).trim();
            if(!line.isEmpty() && !line.startsWith("#")) next.addLast(line);
        }
    }
    @SubscribeEvent public void onFrame(TickEvent.RenderTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || shot==null || done || world==null) return;
        if (shot.equals("guide") && mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiContainer) {
            // Exercise the actual container draw hook without taking control of the desktop cursor.
            mc.currentScreen.drawScreen(12,mc.currentScreen.height-12,0);
        }
        String name=String.format(Locale.ROOT,"%07d-%s.png",tick,shot);
        IChatComponent result=ScreenShotHelper.saveScreenshot(stage.toFile(),name,mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
        event("IMAGE "+name+" "+result.getUnformattedText());
        shot=null;
    }
    @SubscribeEvent public void onTick(TickEvent.ClientTickEvent e) {
        if(done) return;
        if(e.phase==TickEvent.Phase.END) {
            if(launched && mc.theWorld!=null && Mouse.isGrabbed()) Mouse.setGrabbed(false);
            return;
        }
        try {
            clock++;
            if(!launched) {
                if(mc.currentScreen instanceof GuiMainMenu && ++menuTicks>=12) launch();
                return;
            }
            if(Files.exists(stage.resolve("stop"))){leave();return;}
            p=mc.thePlayer;
            world=mc.theWorld;
            if(p==null || world==null || mc.playerController==null) {
                if(clock%200==0) event("LOADING "+mc.currentScreen);
                if(joined || clock>2400 || mc.currentScreen instanceof GuiDisconnected) {
                    event("ERROR disconnected or load timeout "+mc.currentScreen);
                    leave();
                }
                return;
            }
            tick++;
            if(!joined){
                if(!p.onGround && !p.isInWater() || !PlayerStateModule.get(p).usesServerFoodEnergy()) {
                    if(tick%100==0) event("PENDING "+snapshot());
                    if(tick>900) {event("ERROR no authoritative spawn");leave();}
                    return;
                }
                joined=true;
                if(p.capabilities.isCreativeMode || p.capabilities.allowFlying || world.difficultySetting!=EnumDifficulty.HARD)
                    throw new AssertionError("Expected ordinary hard survival");
                event("READY "+p.getCommandSenderName()+" difficulty="+world.difficultySetting+" "+snapshot());
                shot="arrival";
            }
            clearKeys();
            if(mc.currentScreen==null) mc.inGameHasFocus=true;
            if(tick-lastReport>=20 && !idle) {
                lastReport=tick;
                String summary=summary();
                if(!summary.equals(lastSnapshot)){event("STATE "+snapshot());lastSnapshot=summary;}
            }
            if(waiting>0){waiting--;return;}
            if(command==null) {
                if(next.isEmpty() && (!idle || clock%5==0)) load();
                if(next.isEmpty()) {
                    if(!idle) {
                        event("IDLE "+snapshot());
                        idle=true;
                        if(role.equals("solo") && mc.currentScreen==null) mc.displayGuiScreen(new GuiIngameMenu());
                    }
                    if(!role.equals("solo") && ++inactive>=6000) leave();
                    return;
                }
                if(paused()) {mc.displayGuiScreen(null);waiting=2;return;}
                inactive=0;
                idle=false;
                String line=next.removeFirst();
                event("INPUT "+line);
                command=line.split(" +");
                elapsed=0;
                gathering=false;
                path=null;
                hunted=null;
                picked=null;
                if(p.getHealth()<=0 && !Arrays.asList("info","shot","respawn","quit","wait","scan").contains(command[0])) {
                    event("DIED "+snapshot());
                    next.clear();
                    command=null;
                    shot="death";
                    return;
                }
            }
            elapsed++;
            if(elapsed>1 && p.getHealth()<=0 && !command[0].equals("respawn")){
                event("DIED "+snapshot());
                command=null;
                next.clear();
                shot="death";
                return;
            }
            if(execute()) command=null;
        } catch(Throwable error){
            error.printStackTrace(log);
            log.flush();
            error.printStackTrace();
            leave();
        }
    }

    private static void hold(KeyBinding key,boolean down) { KeyBinding.setKeyBindState(key.getKeyCode(),down); }
    private void clearKeys(){
        hold(mc.gameSettings.keyBindAttack,false);
        hold(mc.gameSettings.keyBindUseItem,false);
        hold(mc.gameSettings.keyBindJump,false);
        hold(mc.gameSettings.keyBindSneak,false);
        hold(mc.gameSettings.keyBindForward,false);
    }
    private String summary(){
        PlayerState s=PlayerStateModule.get(p);
        return "hp="+p.getHealth()+" xp="+s.getRawXp()+" S="+s.getSatiation()+" N="+s.getNutrition()+" inv="+inventory();
    }
    private String snapshot(){
        return String.format(Locale.ROOT,"xyz=%.2f,%.2f,%.2f %s cursor=%s hot=%d screen=%s players=%d",p.posX,p.boundingBox.minY,p.posZ,
            summary(),stack(p.inventory.getItemStack()),p.inventory.currentItem,
            mc.currentScreen==null?"world":mc.currentScreen.getClass().getSimpleName(),world.playerEntities.size());
    }
    private String inventory(){
        StringBuilder out=new StringBuilder();
        ItemStack[] items=p.inventory.mainInventory;
        for(int i=0;i<items.length;i++) if(items[i]!=null) out.append(i).append('=').append(stack(items[i])).append(' ');
        return out.toString().trim();
    }
    private static String id(Item item) {return Item.itemRegistry.getNameForObject(item).replace("minecraft:","").replace("mitenewera:","");}
    private static String id(Block block) {return Block.blockRegistry.getNameForObject(block).replace("minecraft:","").replace("mitenewera:","");}
    private static String stack(ItemStack stack) {
        if(stack==null) return "-";
        return id(stack.getItem())+":"+stack.getItemDamage()+"x"+stack.stackSize+
            (stack.getItem().isDamageable()?"/"+stack.getMaxDamage():"")+
            (stack.hasTagCompound() && stack.getTagCompound().hasKey("MNEQuality",3)?
                "#"+stack.getTagCompound().getInteger("MNEQuality"):"");
    }
    private void inspect(){
        event("OBSERVE "+snapshot());
        Container menu=p.openContainer;
        StringBuilder contents=new StringBuilder();
        for(int i=0;i<menu.inventorySlots.size();i++) if(menu.getSlot(i).getHasStack())
            contents.append(i).append('=').append(stack(menu.getSlot(i).getStack())).append(' ');
        event("SLOTS "+menu.windowId+" "+contents);
        TimedCrafting view=TimedCrafting.of(menu);
        if(view!=null && view.recipe()!=null)
            event("QUOTE "+view.recipe().getId()+" "+view.elapsed()+"/"+view.period()+" reason="+view.message());
    }
    private void scan(){
        int radius=Math.min(96,integer(1));
        Map<String,Double> distances=new TreeMap<>();
        Map<String,String> nearest=new TreeMap<>();
        for(int x=bx()-radius;x<=bx()+radius;x++) for(int z=bz()-radius;z<=bz()+radius;z++){
            if(!world.blockExists(x,64,z)) continue;
            int top=world.getHeightValue(x,z);
            for(int y=top+1;y>=top-1;y--) {
                Block b=world.getBlock(x,y,z);
                if(b==Blocks.air) continue;
                double d=dist(x+.5,y+.5,z+.5);
                String kind=id(b);
                if(d<distances.getOrDefault(kind,Double.MAX_VALUE)){
                    nearest.put(kind,x+","+y+","+z+":"+world.getBlockMetadata(x,y,z));
                    distances.put(kind,d);
                }
            }
        }
        event("SURFACE "+nearest);
        StringBuilder mobs=new StringBuilder();
        for(Object object:world.loadedEntityList){
            Entity e=(Entity)object;
            if(e==p || e.isDead || e.getDistanceSqToEntity(p)>radius*radius) continue;
            if(!(e instanceof EntityLivingBase || e instanceof EntityItem)) continue;
            mobs.append(e instanceof EntityItem?stack(((EntityItem)e).getEntityItem()):e.getClass().getSimpleName())
                .append('@').append(e.getEntityId()).append('(').append(floor(e.posX)).append(',').append(floor(e.boundingBox.minY))
                .append(',').append(floor(e.posZ)).append(") ");
        }
        event("NEARBY "+mobs);
    }

    private static int floor(double v){return MathHelper.floor_double(v);}
    private int bx(){return floor(p.posX);}
    private int by(){return floor(p.boundingBox.minY+.01);}
    private int bz(){return floor(p.posZ);}
    private int integer(int i){return Integer.parseInt(command[i]);}
    private double value(int i){return Double.parseDouble(command[i]);}
    private double dist(double x,double y,double z){return p.getDistanceSq(x,y,z);}
    private void look(double x,double y,double z) {
        double dx=x-p.posX,dz=z-p.posZ,dy=y-p.getPosition(1).yCoord;
        p.rotationYaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
        p.rotationPitch=(float)-Math.toDegrees(Math.atan2(dy,Math.sqrt(dx*dx+dz*dz)));
    }
    private boolean target(int x,int y,int z) {
        for(double[] probe:PROBES) {
            look(x+probe[0],y+probe[1],z+probe[2]);
            MovingObjectPosition hit=p.rayTrace(mc.playerController.getBlockReachDistance(),1);
            if(hit!=null && hit.typeOfHit==MovingObjectPosition.MovingObjectType.BLOCK && hit.blockX==x && hit.blockY==y && hit.blockZ==z) return true;
        }
        return false;
    }
    private void click(int index,int button,int mode) {
        mc.playerController.windowClick(p.openContainer.windowId,index,button,mode,p);
    }
    private void key(KeyBinding key){mc.entityRenderer.getMouseOver(1);hold(key,true);KeyBinding.onTick(key.getKeyCode());}
    private boolean execute() throws Exception {
        switch(command[0]){
            case "info":inspect();break;
            case "pit":return pit();
            case "stock":return stock();
            case "near":return near();
            case "feed":return feed();
            case "hop":return hop();
            case "until":
                if(world.getWorldTime()%24000<integer(1) && elapsed<=integer(2))return false;
                event("TIME "+world.getWorldTime());break;
            case "block":{
                int x=integer(1),y=integer(2),z=integer(3);
                event("AT "+x+" "+y+" "+z+" "+id(world.getBlock(x,y,z))+":"+world.getBlockMetadata(x,y,z)+
                    " visible="+target(x,y,z)+" light="+world.getBlockLightValue(x,y,z));
                break;
            }
            case "face":
                if(target(integer(1),integer(2),integer(3))) {
                    MovingObjectPosition hit=p.rayTrace(mc.playerController.getBlockReachDistance(),1);
                    event("FACE "+hit.sideHit);
                }else event("MISS face");
                waiting=4;break;
            case "seek":
                if(elapsed==1 && !nearest(command[1],integer(2),false)) {event("MISS visible "+command[1]);break;}
                if(elapsed>integer(3) || target(digX,digY,digZ))break;
                towards(digX+.5,digY+1,digZ+.5);return false;
            case "scan":scan();break;
            case "map":map();break;
            case "go":
                if(flat(value(1),value(3))<.36 && Math.abs(p.boundingBox.minY-value(2))<1.3){waiting=5;break;}
                if(elapsed>integer(4)) {event("SHORT "+snapshot());break;}
                towards(value(1),value(2),value(3));return false;
            case "hunt":return hunt();
            case "collect":return collect();
            case "craft":return craft();
            case "hold":return equip();
            case "discard":p.dropOneItem(false);waiting=5;break;
            case "place":return place();
            case "repeat":
                for(int i=0;i<integer(1);i++)next.addFirst(String.join(" ",Arrays.copyOfRange(command,2,command.length)));
                break;
            case "expect":
                if(count(command[1])<integer(2)){
                    event("FAIL expected "+command[1]+" "+integer(2)+" "+snapshot());
                    next.clear();
                } else event("PASS "+command[1]+" "+count(command[1]));
                break;
            case "shot":if(!command[1].matches("[a-zA-Z0-9-]+"))throw new IllegalArgumentException();
                shot=command[1];waiting=4;break;
            case "look":look(value(1),value(2),value(3));waiting=3;break;
            case "wait":waiting=integer(1);break;
            case "quit":leave();break;
            case "respawn":
                if(p.getHealth()<=0){p.respawnPlayer();mc.displayGuiScreen(null);waiting=32;}
                break;
            case "select":
                if(integer(1)<0 || integer(1)>8) throw new IllegalArgumentException();
                p.inventory.currentItem=integer(1);waiting=3;break;
            case "inventory":
                if(mc.currentScreen==null)mc.displayGuiScreen(new GuiInventory(p));
                waiting=3;break;
            case "close":if(mc.currentScreen!=null)p.closeScreen();waiting=5;break;
            case "click":
                if(mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiContainer)
                    click(integer(1),integer(2),integer(3));
                else event("MISS no container");
                waiting=3;break;
            case "dig":{
                int x=integer(1),y=integer(2),z=integer(3);
                if(world.isAirBlock(x,y,z)){event("REMOVED "+elapsed);waiting=12;break;}
                if(elapsed>800 || !target(x,y,z)){event("MISS dig "+p.rayTrace(4.5,1));break;}
                hold(mc.gameSettings.keyBindAttack,true);return false;
            }
            case "harvest":{
                if(elapsed>integer(2) || !PlayerStateModule.get(p).hasFoodEnergy())break;
                if(gather(command[1]))return false;
                event("NO TARGET "+command[1]);
                break;
            }
            case "use":
                if(target(integer(1),integer(2),integer(3))) key(mc.gameSettings.keyBindUseItem);
                else event("MISS use");
                waiting=8;break;
            case "eat":
                look(p.posX,p.posY+5,p.posZ+.01);
                if(elapsed==1) key(mc.gameSettings.keyBindUseItem);
                else if(p.isUsingItem() && elapsed<=32)hold(mc.gameSettings.keyBindUseItem,true);
                else {waiting=5;break;}
                return false;
            case "walk":
                if(elapsed>integer(3))break;
                look(value(1),p.posY,value(2));
                hold(mc.gameSettings.keyBindForward,true);
                hold(mc.gameSettings.keyBindJump,p.isCollidedHorizontally || p.isInWater());
                return false;
            default:throw new IllegalArgumentException("Unknown route input "+command[0]);
        }
        return true;
    }

    private int digX,digY,digZ;
    private static final double[][] PROBES={{.5,.5,.5},{.5,.15,.5},{.5,.85,.5},{.15,.5,.5},{.85,.5,.5},
        {.5,.5,.15},{.5,.5,.85},{.2,.8,.2},{.2,.8,.8},{.8,.8,.2},{.8,.8,.8}};
    private boolean gathering;
    private boolean gather(String kind) {
        if(gathering && !kind.equals(id(world.getBlock(digX,digY,digZ)))) {
            event("REMOVED "+kind+" "+digX+" "+digY+" "+digZ);
            gathering=false;
            waiting=6;
            return true;
        }
        if(!gathering) {
            double best=Double.POSITIVE_INFINITY;
            for(int y=by()-3;y<=by()+5;y++) for(int x=bx()-4;x<=bx()+4;x++) for(int z=bz()-4;z<=bz()+4;z++){
                double d=dist(x+.5,y+.5,z+.5);
                if(d>=best || d>23 || !kind.equals(id(world.getBlock(x,y,z))) ||
                    x==bx() && z==bz() && y<by() || !target(x,y,z))continue;
                digX=x;
                digY=y;
                digZ=z;
                best=d;
            }
            if(!Double.isFinite(best)) return false;
            gathering=true;
            event("TARGET "+kind+" "+digX+" "+digY+" "+digZ);
        }
        if(!target(digX,digY,digZ)){gathering=false;return false;}
        hold(mc.gameSettings.keyBindAttack,true);
        return true;
    }

    private void map(){
        int r=Math.min(integer(1),36);
        event("MAP x="+(bx()-r)+".."+(bx()+r)+" z="+(bz()-r)+".."+(bz()+r)+" feet="+by());
        for(int z=bz()-r;z<=bz()+r;z++){
            StringBuilder row=new StringBuilder();
            for(int x=bx()-r;x<=bx()+r;x++){
                if(x==bx() && z==bz()){row.append('@');continue;}
                if(!world.blockExists(x,64,z)){row.append('?');continue;}
                int y=world.getHeightValue(x,z)-1;
                Block b=world.getBlock(x,y,z);
                char symbol=b==Blocks.grass?'.':b==Blocks.gravel?'g':b==Blocks.stone?'#':b==Blocks.water?'~':
                    b==Blocks.sand?'s':b==Blocks.leaves?'L':b==Blocks.dirt?'d':b==Blocks.coal_ore?'c':
                    b==Blocks.log?'T':b==Blocks.snow?'*':b==Blocks.clay?'C':'?';
                row.append(symbol);
            }
            event(z+" "+row);
        }
    }
    private double flat(double x,double z){return (x-p.posX)*(x-p.posX)+(z-p.posZ)*(z-p.posZ);}
    private PathEntity path;
    private void towards(double x,double y,double z){
        double horizontal=flat(x,z);
        double nextHeight=y;
        if(horizontal>3 && (path==null || path.isFinished() || elapsed%15==0)) {
            // Client-side route planning. The game applies walking, jumping and collisions.
            double scale=Math.min(1,40/Math.sqrt(horizontal));
            path=world.getEntityPathToXYZ(p,floor(p.posX+(x-p.posX)*scale),floor(y),floor(p.posZ+(z-p.posZ)*scale),
                48,true,false,false,true);
        }
        while(path!=null && !path.isFinished() && horizontal>3){
            Vec3 point=path.getPosition(p);
            if(flat(point.xCoord,point.zCoord)<.46){path.incrementPathIndex();continue;}
            x=point.xCoord;z=point.zCoord;nextHeight=point.yCoord;
            break;
        }
        look(x,p.posY-.02,z);
        hold(mc.gameSettings.keyBindForward,true);
        hold(mc.gameSettings.keyBindJump,p.isInWater() || p.onGround && (p.isCollidedHorizontally ||
            nextHeight-p.boundingBox.minY>.4 && flat(x,z)<2));
    }

    private EntityAnimal hunted;
    private int hitTime;
    private boolean hunt(){
        if(elapsed>integer(2)) {event("MISS hunt");return true;}
        if(hunted==null){
            double best=48*48;
            for(Object obj:world.loadedEntityList){
                if(!(obj instanceof EntityAnimal))continue;
                EntityAnimal mob=(EntityAnimal)obj;
                if(!mob.getClass().getSimpleName().equals("Entity"+command[1]) || mob.isChild() || !mob.isEntityAlive())continue;
                double d=mob.getDistanceSqToEntity(p);
                if(d>=best || !p.canEntityBeSeen(mob))continue;
                best=d;hunted=mob;
            }
            if(hunted==null){event("MISS no visible "+command[1]);return true;}
            event("TRACK "+command[1]+" "+hunted.getEntityId());
        }
        if(!hunted.isEntityAlive()){
            event("KILL "+command[1]+" "+hunted.getEntityId());
            waiting=12;
            next.addFirst("collect 6 100");
            return true;
        }
        if(flat(hunted.posX,hunted.posZ)>3.0) towards(hunted.posX,hunted.boundingBox.minY,hunted.posZ);
        look(hunted.posX,hunted.boundingBox.minY+hunted.height*.62,hunted.posZ);
        if(p.getDistanceSqToEntity(hunted)<10 && tick-hitTime>=11) {
            mc.entityRenderer.getMouseOver(1);
            MovingObjectPosition hit=mc.objectMouseOver;
            if(hit!=null && hit.entityHit==hunted){
                key(mc.gameSettings.keyBindAttack);
                hitTime=tick;
                event("ATTACK "+hunted.getEntityId()+" hp="+hunted.getHealth());
            }else if(hit!=null && hit.typeOfHit==MovingObjectPosition.MovingObjectType.BLOCK &&
                world.getBlock(hit.blockX,hit.blockY,hit.blockZ)==Blocks.tallgrass) {
                hold(mc.gameSettings.keyBindAttack,true);
            }else hold(mc.gameSettings.keyBindForward,true);
        }
        return false;
    }
    private EntityItem picked;
    private boolean collect(){
        if(elapsed>integer(2))return true;
        if(picked==null || picked.isDead) {
            picked=null;path=null;
            double best=integer(1)*integer(1);
            for(Object obj:world.loadedEntityList){
                if(!(obj instanceof EntityItem))continue;
                EntityItem item=(EntityItem)obj;
                if(item.isDead || Math.abs(p.boundingBox.minY-item.posY)>3 ||
                    command.length>3 && !matches(item.getEntityItem(),command[3])) continue;
                double d=item.getDistanceSqToEntity(p);
                if(d>best)continue;
                best=d;picked=item;
            }
            if(picked==null) {waiting=5;return true;}
            event("PICKUP "+stack(picked.getEntityItem()));
        }
        if(flat(picked.posX,picked.posZ)>.14 || Math.abs(p.boundingBox.minY-picked.posY)>.9)
            towards(picked.posX,picked.posY,picked.posZ);
        if(p.isInWater()) hold(mc.gameSettings.keyBindJump,p.getAir()<110 || p.boundingBox.minY<picked.posY-.5);
        return false;
    }
    private boolean matches(ItemStack stack,String spec) {
        if(spec.equals("empty"))return stack==null;
        if(stack==null)return false;
        String[] parts=spec.split(":");
        return id(stack.getItem()).equals(parts[0]) && (parts.length==1 || Integer.parseInt(parts[1])==stack.getItemDamage());
    }
    private int count(String spec) {
        int sum=0;
        for(ItemStack stack:p.inventory.mainInventory)if(stack!=null && matches(stack,spec))sum+=stack.stackSize;
        return sum;
    }
    private boolean fail(String reason){
        event("FAIL "+reason+" "+snapshot());
        inspect();
        shot="refusal";
        next.clear();
        return true;
    }
    private boolean equip(){
        if(mc.currentScreen!=null && !(mc.currentScreen instanceof GuiInventory)){
            p.closeScreen();waiting=5;return false;
        }
        if(elapsed>15)return fail("could not equip "+command[1]);
        for(int i=0;i<36;i++){
            if(!matches(p.inventory.mainInventory[i],command[1]))continue;
            if(i<9){
                if(mc.currentScreen!=null)p.closeScreen();
                p.inventory.currentItem=i;
                event("HELD "+i+" "+command[1]);
                waiting=4;return true;
            }
            if(mc.currentScreen==null){mc.displayGuiScreen(new GuiInventory(p));waiting=4;return false;}
            Slot slot=p.inventoryContainer.getSlotFromInventory(p.inventory,i);
            click(slot.slotNumber,8,2);
            waiting=5;return false;
        }
        return fail("no "+command[1]);
    }
    private boolean place(){
        int x=integer(1),y=integer(2),z=integer(3);
        if(elapsed==1){
            if(!world.isAirBlock(x,y,z) || p.getHeldItem()==null)return fail("cannot place");
            if(!support(x,y,z))return fail("support not reachable");
            key(mc.gameSettings.keyBindUseItem);
            waiting=9;return false;
        }
        if(world.isAirBlock(x,y,z))return fail("placement rejected");
        event("PLACED "+id(world.getBlock(x,y,z))+":"+world.getBlockMetadata(x,y,z));
        return true;
    }

    private boolean support(int x,int y,int z) {
        double reach=mc.playerController.getBlockReachDistance();
        for(int face:new int[]{1,3,2,4,5,0}){
            int dx=Facing.offsetsXForSide[face],dy=Facing.offsetsYForSide[face],dz=Facing.offsetsZForSide[face];
            int ax=x-dx,ay=y-dy,az=z-dz;
            if(world.isAirBlock(ax,ay,az))continue;
            for(double[] probe:PROBES) {
                look(ax+(dx==0?probe[0]:.5+.499*dx),ay+(dy==0?probe[1]:.5+.499*dy),az+(dz==0?probe[2]:.5+.499*dz));
                MovingObjectPosition hit=p.rayTrace(reach,1);
                if(hit!=null && hit.typeOfHit==MovingObjectPosition.MovingObjectType.BLOCK && hit.blockX==ax &&
                    hit.blockY==ay && hit.blockZ==az && hit.sideHit==face) return true;
            }
        }
        return false;
    }
    private int jumpY;
    private boolean hop() {
        if(elapsed==1)jumpY=by();
        if(elapsed>35)return fail("could not pillar");
        if(!world.isAirBlock(bx(),jumpY,bz())){waiting=9;return true;}
        look(p.posX,p.posY-3,p.posZ+.001);
        hold(mc.gameSettings.keyBindJump,true);
        if(p.boundingBox.minY-jumpY>1 && support(bx(),jumpY,bz())){
            key(mc.gameSettings.keyBindUseItem);waiting=5;
        }
        return false;
    }
    private void plan(String... actions) {
        for(int i=actions.length-1;i>=0;i--)next.addFirst(actions[i]);
    }
    private boolean feed() {
        PlayerState st=PlayerStateModule.get(p);
        if(st.getSatiation()+st.getNutrition()>integer(1))return true;
        for(String kind:new String[]{"cooked_beef","cooked_porkchop","cooked_lamb","cooked_chicken","bread",
            "beef","porkchop","lamb","mushroom_stew","apple","orange","banana","wheat_seeds","chicken"}){
            if(count(kind)==0)continue;
            if(st.getNutrition()>2 && st.getSatiation()>=1 && !kind.equals("wheat_seeds"))continue;
            event("MEAL "+kind);
            plan("hold "+kind,"eat");
            return true;
        }
        if(!st.hasFoodEnergy())return fail("out of food");
        return true;
    }
    /** Re-place only material picked up in play. Use a spot within reach and pickup range. */
    private boolean pit(){
        int x=integer(1),y=integer(2),z=integer(3),limit=integer(4);
        if(limit<=0)return true;
        boolean empty=world.isAirBlock(x,y,z);
        if(empty && count("gravel:0")==0){event("OUT gravel "+snapshot());return true;}
        if(!empty && world.getBlock(x,y,z)!=Blocks.gravel)return fail("pit occupied");
        String rest="pit "+x+" "+y+" "+z+" "+(limit-1);
        String block=x+" "+y+" "+z;
        String tool=count("flint_shovel")>0?"flint_shovel":count("wool")>0?"wool":count("sinew")>0?"sinew":
            count("leather")>0?"leather":count("dirt")>0?"dirt":"empty";
        plan("feed 4","hold "+tool,"dig "+block,"wait 4",rest);
        if(empty)plan("hold gravel:0","place "+block);
        return true;
    }
    /** Find an exposed target by rays from the local player's eye. */
    private boolean nearest(String kind,int radius,boolean skipUnderfoot) {
        radius=Math.min(24,radius);
        double best=Double.POSITIVE_INFINITY;
        for(int y=by()-Math.min(radius,6);y<=by()+Math.min(radius,7);y++)
            for(int x=bx()-radius;x<=bx()+radius;x++) for(int z=bz()-radius;z<=bz()+radius;z++) {
                double d=dist(x+.5,y+.5,z+.5);
                if(d>=best || d>radius*radius || !world.blockExists(x,y,z) ||
                    skipUnderfoot && x==bx() && z==bz() && y<by() || !kind.equals(id(world.getBlock(x,y,z))))continue;
                Vec3 eye=p.getPosition(1);
                MovingObjectPosition hit=world.rayTraceBlocks(eye,Vec3.createVectorHelper(x+.5,y+.5,z+.5));
                if(hit==null || hit.blockX!=x || hit.blockY!=y || hit.blockZ!=z)continue;
                best=d;digX=x;digY=y;digZ=z;
            }
        if(!Double.isFinite(best))return false;
        event("EXPOSED "+kind+" "+digX+" "+digY+" "+digZ);
        return true;
    }
    private boolean near(){
        int radius=Math.min(16,integer(2)),size=0;
        for(int y=by()-5;y<=by()+6;y++)for(int x=bx()-radius;x<=bx()+radius;x++)
            for(int z=bz()-radius;z<=bz()+radius;z++){
                if(!world.blockExists(x,y,z) || !command[1].equals(id(world.getBlock(x,y,z))))continue;
                MovingObjectPosition hit=world.rayTraceBlocks(p.getPosition(1),Vec3.createVectorHelper(x+.5,y+.5,z+.5));
                if(hit==null || hit.blockX!=x || hit.blockY!=y || hit.blockZ!=z)continue;
                event("VISIBLE "+command[1]+" "+x+" "+y+" "+z+" "+world.getBlockMetadata(x,y,z));
                if(++size==24)return true;
            }
        event("VISIBLE count="+size);
        return true;
    }
    private boolean stock(){
        String kind=command[1];
        int limit=integer(2);
        if(limit<=0 || command.length>5 && count(command[4])>=integer(5))return true;
        if(!nearest(kind,integer(3),true)) {event("OUT visible "+kind);return true;}
        // feed can consume the last seed before hold. Select only tools or non-food stacks here.
        String tool=kind.equals("gravel") && count("flint_shovel")>0?"flint_shovel":
            kind.equals("log") && count("flint_hatchet")>0?"flint_hatchet":
            kind.equals("leaves") && count("flint_knife")>0?"flint_knife":
            count("wool")>0?"wool":count("leather")>0?"leather":count("sinew")>0?"sinew":
            count("dirt")>0?"dirt":"empty";
        command[2]=String.valueOf(limit-1);
        plan("feed 4","hold "+tool,"seek "+kind+" "+integer(3)+" 110","dig "+digX+" "+digY+" "+digZ,
            "collect 5 60",String.join(" ",command));
        return true;
    }

    private int baseline,craftStart;
    private boolean clicked,previewed;
    private final Deque<int[]> clicks=new ArrayDeque<>();
    private boolean craft(){
        CraftingRecipe recipe=EarlyRecipes.INSTANCE.at(integer(1));
        String result=recipe.getOutputId().substring(5)+":"+EarlyRecipes.INSTANCE.subtype(recipe);
        if(elapsed==1){
            baseline=count(result);
            previewed=false;clicked=false;clicks.clear();
            if(mc.currentScreen==null){mc.displayGuiScreen(new GuiInventory(p)); waiting=4;}
            return false;
        }
        Container menu=p.openContainer;
        TimedCrafting view=TimedCrafting.of(menu);
        if(view==null || mc.currentScreen==null)return fail("missing grid");
        if(elapsed==2){
            int n=menu instanceof ToolBench.Menu?3:2;
            int width=recipe.isShaped()?recipe.getWidth():n;
            if(recipe.isShaped() && (recipe.getWidth()>n || recipe.getHeight()>n))return fail("grid size");
            if(p.inventory.getItemStack()!=null)return fail("cursor occupied");
            for(int i=1;i<=n*n;i++)if(menu.getSlot(i).getHasStack())return fail("grid occupied");
            int[] remaining=new int[36];
            for(int i=0;i<36;i++){
                ItemStack item=p.inventory.mainInventory[i];
                remaining[i]=item==null?0:item.stackSize;
            }
            int pos=0;
            for(CraftingRecipe.Ingredient part:recipe.getIngredients()){
                int dest=1+pos/width*n+pos%width;
                pos++;
                if(part==null)continue;
                String wanted=part.getItemId().substring(5)+(part.getSubtype()==32767?"":":"+part.getSubtype());
                int i=0;
                while(i<36 && (remaining[i]==0 || !matches(p.inventory.mainInventory[i],wanted)))i++;
                if(i==36)return fail("ingredient "+wanted);
                Slot source=menu.getSlotFromInventory(p.inventory,i);
                clicks.add(new int[]{source.slotNumber,0});
                clicks.add(new int[]{dest,1});
                if(--remaining[i]>0)clicks.add(new int[]{source.slotNumber,0});
            }
            return false;
        }
        if(!clicks.isEmpty()){
            int[] a=clicks.removeFirst();
            event("CLICK "+menu.windowId+" "+a[0]+" "+a[1]);
            click(a[0],a[1],0);
            if(clicks.isEmpty())waiting=7;
            return false;
        }
        if(!clicked){
            inspect();
            if(view.recipe()!=recipe || view.message()!=TimedCrafting.READY)return fail("not ready #"+integer(1));
            click(0,0,0);
            clicked=true;
            craftStart=tick;
            waiting=5;return false;
        }
        if(!previewed && view.elapsed()>=view.period()/3 && view.elapsed()>0) {
            shot="craft-"+integer(1);
            event("PROGRESS "+view.elapsed()+"/"+view.period());
            previewed=true;
        }
        if(count(result)==baseline+recipe.getOutputCount()){
            if(p.inventory.getItemStack()!=null)return fail("cursor left");
            event("CRAFTED "+integer(1)+" "+snapshot());
            waiting=4;
            return true;
        }
        if(tick-craftStart>Math.max(120,view.period()+70))return fail("craft timeout");
        return false;
    }
}
