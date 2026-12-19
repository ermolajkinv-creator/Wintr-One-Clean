package com.nachofarm.farm;

public enum TypeA {
    PET("Погладить", 1, 0),
    PLAY("Поиграть с мячиком", 2, 0),
    TREAT("Угостить рыбным печеньем", 3, 2),
    FISH("Угостить рыбкой", 4, 0);

    public static final TypeA d = PLAY;
    public static final TypeA e = FISH;
    public static final com.nachofarm.runtime.d.TypeA f = new com.nachofarm.runtime.d.TypeA(values());
    public final String a;
    public final int b;
    public final int c;

    TypeA(String label, int amount, int cost) {
        a = label;
        b = amount;
        c = cost;
    }
}
