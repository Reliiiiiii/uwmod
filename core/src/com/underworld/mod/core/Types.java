package com.underworld.mod.core;

public final class Types {
    private Types() {}

    public enum Trait { FRIENDLY, SHY, IMPATIENT, PATIENT, HARDWORKING, LAZY, SUSPICIOUS, TRUSTING, GENEROUS, GREEDY, EXTROVERTED, INTROVERTED }
    public enum Mood { NEUTRAL, HAPPY, SAD, ANGRY, TIRED, FRUSTRATED, RELAXED }
    public enum Activity { SLEEP, HOME, COMMUTE_WORK, WORK, BREAK, LEISURE, DINING }
    public enum Pizza {
        MARGHERITA(3, 9), PEPPERONI(4, 11), MUSHROOM(4, 10), VEGGIE(4, 10);
        public final int cost, basePrice;
        Pizza(int cost, int basePrice) { this.cost = cost; this.basePrice = basePrice; }
    }

    /**
     * Daily schedule template. wake is a minute of day; the other values are minutes after waking,
     * which lets night shifts cross midnight without special cases.
     */
    public enum Job {
        OFFICE(360, 120, 360, 420, 660, 1020),
        SHOPKEEPER(420, 120, 420, 480, 720, 990),
        STUDENT(420, 90, 300, 360, 540, 990),
        WAREHOUSE(300, 90, 360, 390, 630, 1000),
        RESTAURANT(480, 120, 360, 390, 840, 960),
        POLICE(360, 60, 360, 420, 660, 1000),
        NIGHT(900, 420, 660, 720, 900, 1020),
        UNEMPLOYED(540, -1, -1, -1, -1, 960),
        RETIRED(360, -1, -1, -1, -1, 900);

        public final int wake, workStart, breakStart, breakEnd, workEnd, bed;
        Job(int wake, int ws, int bs, int be, int we, int bed) {
            this.wake = wake; workStart = ws; breakStart = bs; breakEnd = be; workEnd = we; this.bed = bed;
        }
        public Activity activityAt(int minuteOfDay, int personalOffset) {
            int t = Math.floorMod(minuteOfDay - wake - personalOffset, 1440);
            if (t >= bed) return Activity.SLEEP;
            if (workStart < 0) return t < 90 || t > bed - 180 ? Activity.HOME : Activity.LEISURE;
            if (t < workStart - 45) return Activity.HOME;
            if (t < workStart) return Activity.COMMUTE_WORK;
            if (t >= breakStart && t < breakEnd) return Activity.BREAK;
            if (t < workEnd) return Activity.WORK;
            return t > bed - 180 ? Activity.HOME : Activity.LEISURE;
        }
    }
}
