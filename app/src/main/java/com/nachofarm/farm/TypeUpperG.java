package com.nachofarm.farm;

public enum TypeUpperG {
    BOOTS("Быстрые сапоги · +55% к скорости на 90 с", 8),
    FERTILIZER("Удобрение · кукуруза растёт вдвое быстрее на 60 с", 6),
    GROOMING("Двойная порция · вдвое больше начос при следующей стрижке", 9),
    CORN("Мешок кукурузы · 6 початков", 7),
    REST("Кошачья мята · все котики сразу отдохнут", 10);

    public static final TypeUpperG c = GROOMING;
    public static final com.nachofarm.runtime.d.TypeA d = new com.nachofarm.runtime.d.TypeA(values());
    public final String a;
    public final int b;

    TypeUpperG(String label, int cost) {
        a = label;
        b = cost;
    }
}
