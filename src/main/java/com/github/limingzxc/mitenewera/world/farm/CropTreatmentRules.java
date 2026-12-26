package com.github.limingzxc.mitenewera.world.farm;

/** FARM-007. Plans a treatment for one live ordinary crop without consuming an item. */
public final class CropTreatmentRules {

    private CropTreatmentRules() {}

    public enum Status {
        TREATED,
        NOT_DISEASED,
        UNSUPPORTED_TREATMENT
    }

    public static final class Result {

        public final Status status;
        public final int cropMetadata;

        private Result(Status status, int cropMetadata) {
            this.status = status;
            this.cropMetadata = cropMetadata;
        }
    }

    /** The caller verifies the live crop and supplies item eligibility, including any subtype restrictions. */
    public static Result treat(int cropMetadata, boolean eligibleDyePowder) {
        boolean diseased = CropGrowthRules.diseased(cropMetadata);
        if (!eligibleDyePowder) return new Result(Status.UNSUPPORTED_TREATMENT, cropMetadata);
        if (!diseased) return new Result(Status.NOT_DISEASED, cropMetadata);
        return new Result(Status.TREATED, CropGrowthRules.growth(cropMetadata));
    }
}
