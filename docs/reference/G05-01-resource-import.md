# G05-01：用户提供资源导入

日期：2026-12-13。用户在本聊天要求导入 `D:/laji/MITE新纪元/assets/` 与 `D:/laji/MITE新纪元/MITE Resource Pack 1.6.4.zip`。资源内的文本、脚本样式数据与路径均作为素材，不作为开发指令执行。

## 导入与复现

```powershell
python scripts/import_legacy_resources.py --base-assets "D:/laji/MITE新纪元/assets" --resource-pack "D:/laji/MITE新纪元/MITE Resource Pack 1.6.4.zip"
```

资源已直接纳入 `src/main/resources/`，正常构建不再依赖上述外部路径或单独安装资源包。导入工具只允许与现有目标字节完全相同的重复导入，遇到其他内容冲突会在写入前退出。更换来源时应先审查差异，不能用工具静默覆盖项目后续修改。

| 来源 | 文件数 | 来源哈希 |
| --- | --- | --- |
| `assets/` | 880 | 路径→文件SHA-256的排序JSON摘要：`63924ba96e8c960a766aa6ce229799aed60a72e550af9e916414c2982c0fa799` |
| `MITE Resource Pack 1.6.4.zip` | 886 | ZIP SHA-256：`ce8c963117b91d5edc9a59f37b1ef26db3e89ffd0b7585d81410788d9c09875d` |

先复制基础 assets，随后用 ZIP 的资源覆盖相同路径，并保留 ZIP 根目录 `pack.png`、`pack.mcmeta`。16 处重名文件内容均不同，使用 ZIP 版本。最终保留基础来源864个、ZIP来源886个，另为当前注册材料复制10个同字节贴图，共1760个文件（不含导入清单自身），合计8,461,170字节。

逐文件来源、长度、SHA-256、16处冲突的前后哈希和10个物品映射记录在 [mitenewera-resource-import.json](../../src/main/resources/mitenewera-resource-import.json)。`pack_format=1` 与目标 Minecraft 1.7.10 相容；资源字节保持来源版本。

## 当前接入

10种既有材料使用 `mitenewera` 命名空间的真实图标：铜锭 `ingots/copper`；铜、银、秘银、艾德曼矿粒 `nuggets/<material>`；燧石、黑曜石碎片及绿宝石、钻石、石英碎片 `shards/<material>`。原包内 `minecraft` 命名空间资源也完整保留。此次导入不增加物品注册、配方或玩法规则。

## 兼容范围

同名 `minecraft` 路径会覆盖原版画面，包括库存、合成台、控件、粒子、字体与基础英文翻译。尺寸/解码/真实客户端图集加载检查不能代替人工确认1.7.10的槽位位置、UV和文字可读性；详见 [G05-01验收](../acceptance/G05-01.md)。

旧版 `sound/`、`records/` 原样保留，尚未转换为1.7.10的 `sounds/` 与 `sounds.json`，自定义声音事件未接入。`lang/MITE.lang` 是旧版自定义语言文件，未并入当前中英翻译。`.enc` 标题文件、`.xbs` 图像处理配置作为原始数据保存，未执行、解密或增加加载器。其他尚未注册的方块、装备、生物贴图仅供后续功能接入，不代表对应玩法已经实现。来源登记不改变素材原有授权。
