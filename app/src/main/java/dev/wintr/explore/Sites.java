package dev.wintr.explore;
import java.util.regex.*;
import java.net.URLDecoder;
import java.net.URLEncoder;

final class Sites {
    private static double check(double v,double limit){
        if(!Double.isFinite(v)||Math.abs(v)>limit)throw new IllegalArgumentException("Invalid coordinate");
        return v;
    }
    static String search(String query) {
        String q=query.trim();
        if(q.isEmpty()||q.length()>160)throw new IllegalArgumentException("Invalid address");
        try {
            return "https://www.google.com/maps/search/?api=1&query="+URLEncoder.encode(q,"UTF-8");
        } catch(java.io.UnsupportedEncodingException impossible) {
            throw new AssertionError(impossible);
        }
    }
    static String url(String kind,double lat,double lon,double heading){
        String point=check(lat,85.051)+","+check(lon,180),xy=lon+"%2C"+lat;
        heading=(check(heading,3600)%360+360)%360;
        switch(kind){
            case "satellite":return "https://www.google.com/maps/@?api=1&map_action=map&basemap=satellite&center="+point+"&zoom=19";
            case "google":return "https://www.google.com/maps/@?api=1&map_action=map&center="+point+"&zoom=17";
            case "pano":return "https://www.google.com/maps/@?api=1&map_action=pano&viewpoint="+point+"&heading="+heading;
            case "yandex":return "https://yandex.ru/maps/?ll="+xy+"&z=17&l=map";
            case "street":return "https://yandex.ru/maps/?ll="+xy+"&z=17&l=stv%2Csta&panorama%5Bpoint%5D="+xy+"&panorama%5Bdirection%5D="+heading+"%2C0";
            default:throw new IllegalArgumentException("No site");
        }
    }
    static boolean provider(String url){
        if(url==null)return false;
        try{
            java.net.URI u=java.net.URI.create(url);
            String h=u.getHost();
            return "https".equals(u.getScheme())&&h!=null&&(
                h.equals("www.google.com")||h.equals("maps.google.com")||
                h.equals("yandex.ru")||h.equals("yandex.com")||h.equals("www.yandex.ru"));
        }catch(IllegalArgumentException ex){return false;}
    }
    static double[] center(String url){
        if(url==null)return null;
        try{
            String decoded=URLDecoder.decode(url,"UTF-8");
            String num="(-?\\d+(?:\\.\\d+)?)";
            // A Google place may differ considerably from the viewport centre.
            Matcher pin=Pattern.compile("!3d"+num+"!4d"+num).matcher(decoded);
            if(pin.find())return new double[]{check(Double.parseDouble(pin.group(1)),85.051),check(Double.parseDouble(pin.group(2)),180)};
            for(String key:new String[]{"[?&]panorama\\[point\\]=","[?&]ll=","/@","[?&](?:center|viewpoint|query)="}){
                Matcher m=Pattern.compile(key+num+","+num).matcher(decoded);
                if(m.find()){
                    boolean xy=key.contains("ll")||key.contains("panorama");
                    return new double[]{check(Double.parseDouble(m.group(xy?2:1)),85.051),check(Double.parseDouble(m.group(xy?1:2)),180)};
                }
            }
        }catch(Exception ignored){}
        return null;
    }
}
