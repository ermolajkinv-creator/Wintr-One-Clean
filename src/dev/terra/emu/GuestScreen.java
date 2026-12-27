package dev.terra.emu;

/** Size of the emulated display, independently of the size of the host view. */
final class GuestScreen {
    static final int AUTO=0, PHONE=1, COVER=2, INNER=3, LANDSCAPE=4;
    static final String[] LABELS={"Авто · по окну","Телефон","Fold · внешний","Fold · внутренний","Альбомный"};
    static int choose(int w,int h){
        if(w<=0||h<=0)return PHONE;
        float ratio=(float)w/h;
        if(ratio>1.28f)return LANDSCAPE;
        if(ratio>=.72f)return INNER;
        if(ratio<.49f)return COVER;
        return PHONE;
    }
    static int[] size(int form,boolean light){
        // EDK2's text console requires room for at least 80 columns.
        switch(form){
            case COVER:return light?new int[]{720,1560}:new int[]{1080,2340};
            case INNER:return light?new int[]{800,896}:new int[]{1280,1440};
            case LANDSCAPE:return light?new int[]{1280,720}:new int[]{1920,1080};
            default:return light?new int[]{720,1280}:new int[]{1080,1920};
        }
    }
    static String label(int form,boolean light){
        int[] s=size(form,light);return s[0]+" × "+s[1];
    }
}
