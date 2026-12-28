package dev.wintr.suite;

import java.util.Locale;

final class Search {
    static String aliases(String name){
        switch(name){
            case "WinterExplore":return "wintr explore вичуга ивановская область бесплатный город 3d мир 3d свободная ходьба реалистичный от первого лица карты карта яндекс google yandex стритвью улицы панорамы прогулки 360 путешествия гугл maps street view";
            case "SUDO: Wait":return "судо вэйт вейт уэйт уейт ждать ожидание мио аки рин хоррор новелла терминал консоль terminal check char pid";
            case "SUDO: Before":return "судо бефор бифор до школы лето приквел новелла хоррор мио аки рин прогулки";
            case "SUDO: After School":return "судо после школы хоррор новелла мио аки рин school терминал";
            case "SUDO: After Story":return "судо афтер стори мио аки рин терракод terracode история диалоги ии ai продолжение";
            case "Север":return "sever polar night зима поезд танец танцы wardance terranova терранова интернет кооператив онлайн мультиплеер";
            case "Rustfish":return "шахматы chess боты доска движок фен пгн анализ разбор тренер localmind";
            case "Wintr Wave":return "плеер проигрыватель музыка песни треки music audio mp3 аудио эмбиент дождь волна";
            case "Winter Tube":return "youtube ютуб ютюб видео музыка ролики";
            case "WinterT · Инструменты":return "тикток tiktok тик ток клипы";
            case "Winter Browser":return "internet browser браузер интернет сайт вкладки";
            case "TerraCode": case "LocalMind":return "терракод terracode localmind ide код телефон команды управление редактор чат chat ai модели нейросеть ии локалмайнд";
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
    static String index(String title,String desc,String key,String group){
        return fold(title+" "+desc+" "+key+" "+group+" "+aliases(title));
    }
    static String[] words(String input){
        String[] parts=input.trim().split("\\s+");
        for(int i=0;i<parts.length;i++)parts[i]=fold(parts[i]);
        return parts;
    }
    static boolean contains(String haystack,String[] words){
        for(String word:words)if(!haystack.contains(word))return false;
        return true;
    }
    static boolean matches(String input,String title,String desc,String key,String group){
        return contains(index(title,desc,key,group),words(input));
    }
}
