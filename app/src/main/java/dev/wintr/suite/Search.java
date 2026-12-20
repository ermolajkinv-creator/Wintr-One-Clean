package dev.wintr.suite;

import java.util.Locale;

final class Search {
    static String aliases(String name){
        switch(name){
            case "WinterExplore":return "wintr explore вичуга ивановская область бесплатный город 3d мир 3d свободная ходьба реалистичный от первого лица карты карта яндекс google yandex стритвью улицы панорамы прогулки 360 путешествия гугл maps street view";
            case "Север":return "sever polar night зима поезд";
            case "Rustfish":return "шахматы chess боты доска движок фен пгн анализ разбор тренер localmind";
            case "Wintr Wave":return "плеер проигрыватель музыка песни треки music audio mp3 аудио эмбиент дождь волна";
            case "Winter Tube":return "youtube ютуб ютюб видео музыка ролики";
            case "WinterT · Инструменты":return "тикток tiktok тик ток клипы";
            case "Winter Browser":return "internet browser браузер интернет сайт вкладки";
            case "LocalMind":return "чат chat ai модели нейросеть ии локалмайнд";
            case "Gemma 4 E4B":return "джемма гемма модели чат ai нейросеть";
            case "iWinter":return "айфон iphone ipad эмулятор айвинтер ios";
            case "Steam":return "стим стриминг steamlink";
            case "Блокнот":return "notes записки текст заметки";
            case "Phone Case Simulator":return "симулятор кейсы телефоны смартфоны";
            case "Котики":return "котики cats kotiki";
            case "Говорящий Юлик":return "кот yulik talking";
            case "Сигнал":return "signal телефоны";
            case "Winter Island":return "динамический остров dynamic island";
            default:return name.contains("Launcher")?"лаунчер рабочий стол":name.contains("Wintr")?"gd гд геометри даш":"";
        }
    }
    static String fold(String s){return s.toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("[^\\p{L}\\p{N}]","");}
    // QWERTY and ЙЦУКЕН cover the same physical keys. Test a whole word
    // under one layout at a time so that mixed queries such as "wave vep" work.
    private static final String EN="qwertyuiop[]asdfghjkl;'zxcvbnm,.";
    private static final String RU="йцукенгшщзхъфывапролджэячсмитьбю";
    static String swap(String word){
        StringBuilder out=new StringBuilder();
        for(char c:word.toLowerCase(Locale.ROOT).toCharArray()){
            int en=EN.indexOf(c),ru=RU.indexOf(c);
            out.append(en>=0?RU.charAt(en):ru>=0?EN.charAt(ru):c);
        }
        return out.toString();
    }
    static boolean matches(String input,String title,String desc,String key,String group){
        String haystack=fold(title+" "+desc+" "+key+" "+group+" "+aliases(title));
        for(String word:input.trim().split("\s+")){
            String normal=fold(word), alt=fold(swap(word));
            if(normal.isEmpty() || haystack.contains(normal))continue;
            if(alt.isEmpty() || !haystack.contains(alt))return false;
        }
        return true;
    }
}
