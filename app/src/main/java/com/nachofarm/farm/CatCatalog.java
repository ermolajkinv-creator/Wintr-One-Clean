package com.nachofarm.farm;

import dev.wintr.suite.R;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Порядок котиков используется в старых сохранениях. Новых добавляем в конец. */
public final class CatCatalog {
    public static final List<Cat> CATS = Collections.unmodifiableList(Arrays.asList(
        new Cat("МяоХруст", R.drawable.myao),
        new Cat("Юлик", R.drawable.yulik),
        new Cat("Сима", R.drawable.sima),
        new Cat("Волейбольный Котик", R.drawable.volleyball),
        new Cat("Мей Мей (барс)", R.drawable.snow_mei),
        new Cat("Мей Мей", R.drawable.mei),
        new Cat("Маленький котик", R.drawable.small_cat),
        new Cat("Виталик", R.drawable.vitalik),
        new Cat("Котость", R.drawable.kotost),
        new Cat("Ашерсть", R.drawable.ash),
        new Cat("Ачерон", R.drawable.acheron),
        new Cat("Комару", R.drawable.komaru),
        new Cat("Согги", R.drawable.soggy),
        new Cat("Чипи", R.drawable.chipi),
        new Cat("Дуся", R.drawable.dusya),
        new Cat("Кокос", R.drawable.kokos),
        new Cat("Кузя", R.drawable.kuzya),
        new Cat("Ириска", 0), new Cat("Графит", 0),
        new Cat("Снежка", 0), new Cat("Латте", 0),
        new Cat("Пятнышко", 0), new Cat("Черника", 0),
        new Cat("Васаби", 0), new Cat("Плюша", 0)
    ));
    public static final int TOTAL_CATS = CATS.size() * 2;
    public static final List<String> NAMES;

    static {
        List<String> names = new ArrayList<>(CATS.size());
        for (Cat cat : CATS) names.add(cat.name);
        NAMES = Collections.unmodifiableList(names);
    }

    public static final int FIRST_NEW = 17;
    public static final int COLUMNS = 8;
    public static final int ROWS = (TOTAL_CATS + COLUMNS - 1) / COLUMNS;

    public static int restoreId(int id) {
        return id < 0 || id >= TOTAL_CATS ? -1 : id / 2 + id % 2 * CATS.size();
    }

    private CatCatalog() {}

    public static final class Cat {
        public final String name;
        public final int sprite;

        private Cat(String name, int sprite) {
            this.name = name;
            this.sprite = sprite;
        }
    }

    public static int catalogIndex(int farmIndex) {
        return farmIndex % CATS.size();
    }

    /** Преобразует индексы из ранней версии с 28 котиками. */
    public static int fromLegacyIndex(int oldIndex) {
        if (oldIndex >= 0 && oldIndex < 18) {
            int variantOffset = oldIndex % 6 == 0 ? 0 : CATS.size();
            return oldIndex / 6 + variantOffset;
        }
        if (oldIndex >= 18 && oldIndex < 28) return oldIndex - 15;
        return -1;
    }

    /** В файле сохранения у каждого вида есть два соседних постоянных номера. */
    public static int saveId(int farmIndex) {
        if (farmIndex < 0) return -1;
        return 2 * catalogIndex(farmIndex) + farmIndex / CATS.size();
    }
}
