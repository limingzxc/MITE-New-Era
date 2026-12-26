package com.github.limingzxc.mitenewera.world.farm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.farm.CropTreatmentRules.Result;
import com.github.limingzxc.mitenewera.world.farm.CropTreatmentRules.Status;

public class CropTreatmentRulesTest {

    @Test
    public void treatmentClearsOnlyDiseaseAtEveryGrowthStage() {
        for (int growth = 0; growth <= 7; growth++) {
            Result result = CropTreatmentRules.treat(8 + growth, true);
            assertEquals(Status.TREATED, result.status);
            assertEquals(growth, result.cropMetadata);
        }
    }

    @Test
    public void healthyCropsRejectTreatmentWithoutAdvancing() {
        for (int growth = 0; growth <= 7; growth++) {
            Result result = CropTreatmentRules.treat(growth, true);
            assertEquals(Status.NOT_DISEASED, result.status);
            assertEquals(growth, result.cropMetadata);
        }
    }

    @Test
    public void repeatedTreatmentAtSixCannotRipenWheat() {
        Result first = CropTreatmentRules.treat(14, true);
        assertEquals(Status.TREATED, first.status);
        assertEquals(6, first.cropMetadata);
        Result second = CropTreatmentRules.treat(first.cropMetadata, true);
        assertEquals(Status.NOT_DISEASED, second.status);
        assertEquals(6, second.cropMetadata);
    }

    @Test
    public void unsupportedItemLeavesBothHealthyAndDiseasedCropsIntact() {
        for (int crop = 0; crop <= 15; crop++) {
            Result result = CropTreatmentRules.treat(crop, false);
            assertEquals(Status.UNSUPPORTED_TREATMENT, result.status);
            assertEquals(crop, result.cropMetadata);
        }
    }

    @Test
    public void invalidMetadataIsRejectedRegardlessOfItemEligibility() {
        for (int bad : new int[] { -1, 16 }) {
            assertThrows(IllegalArgumentException.class, () -> CropTreatmentRules.treat(bad, true));
            assertThrows(IllegalArgumentException.class, () -> CropTreatmentRules.treat(bad, false));
        }
    }
}
