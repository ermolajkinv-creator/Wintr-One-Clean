package dev.wintr.suite;

public final class SearchTest {
    private static int checked;
    private static void match(boolean expect, String input, String title) {
        boolean actual = Search.matches(input, title, "", "", "");
        if (expect != actual) throw new AssertionError(input + " / " + title);
        checked++;
    }
    public static void main(String[] args) {
        match(true, "музыка wave", "Wintr Wave");
        match(true, "Яндекс панорамы", "WinterExplore");
        match(true, "Google Street View", "WinterExplore");
        match(true, "свободная ходьба", "WinterExplore");
        match(true, "плеер", "Wintr Wave");
        match(true, "chess", "Rustfish");
        match(true, "  ШаХмАтЫ   rust ", "Rustfish");
        match(true, "ЮТУБ", "Winter Tube");
        match(true, "тик ток", "WinterT · Инструменты");
        match(true, "i-os", "iWinter");
        match(true, "игры", "Игры");
        match(true, "СеВеР", "Север");
        match(true, "ГЕММА 4", "Gemma 4 E4B");
        match(true, "поезд", "Север");
        match(true, "кейсы", "Phone Case Simulator");
        match(true, "Notes", "Блокнот");
        match(false, "Север море", "Север");
        match(false, "шахматы", "Winter Browser");
        match(false, "чтение", "iWinter");
        match(true, "", "Steam");
        match(true, ",kjryjn", "Блокнот");
        match(true, "КГЫЕАШЫР", "Rustfish");
        match(true, "wave vepsrf", "Wintr Wave");
        match(false, "ю", "Steam");
        match(false, "абракадабра", "Rustfish");
        if (!Search.fold("Ёлка-зИМа").equals("елказима")) throw new AssertionError("case folding");
        System.out.println("PASS: " + (checked + 1) + " search checks");
    }
}
