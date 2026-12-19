package com.nachofarm.farm;

import java.util.HashSet;

public final class CatCatalogTest {
    public static void main(String[] args) {
        int n=CatCatalog.CATS.size();
        String[] old={"МяоХруст","Юлик","Сима","Волейбольный Котик","Мей Мей (барс)",
            "Мей Мей","Маленький котик","Виталик","Котость","Ашерсть","Ачерон","Комару",
            "Согги","Чипи","Дуся","Кокос","Кузя"};
        assert n==25 && new HashSet<>(CatCatalog.NAMES).size()==n;
        assert CatCatalog.TOTAL_CATS==50;
        assert CatArt.COATS.length==n;
        assert CatCatalog.COLUMNS*CatCatalog.ROWS>=2*n && CatCatalog.ROWS*45<334;
        for(int i=0;i<old.length;i++){
            // 1.3 stored paired IDs even though the in-memory array had two halves.
            for(int twin=0;twin<2;twin++){
                int id=2*i+twin,index=CatCatalog.restoreId(id);
                assert index==i+twin*n && old[i].equals(CatCatalog.NAMES.get(CatCatalog.catalogIndex(index)));
            }
        }
        for(int i=0;i<2*n;i++)assert CatCatalog.restoreId(CatCatalog.saveId(i))==i;
        for(int i=0;i<28;i++)assert CatCatalog.fromLegacyIndex(i)>=0 && CatCatalog.fromLegacyIndex(i)<2*n;
        assert CatCatalog.restoreId(-1)==-1 && CatCatalog.restoreId(2*n)==-1;
        System.out.println("PASS: 34 previous pets, 50 ID round trips, legacy IDs, capacity and palettes");
    }
}
