package dev.wintr.explore;
public class SitesTest {
  public static void main(String[] args) {
    for(String kind:new String[]{"google","satellite","pano","yandex","street"}){
        double[] a=Sites.center(Sites.url(kind,-33.5,151.0,-90));
        assert a!=null&&a[0]==-33.5&&a[1]==151.0;
    }
    assert Sites.center("https://www.google.com/maps/@43.876,-73.987,16z")[1]==-73.987;
    assert Sites.center("https://yandex.ru/maps/?ll=31.323%2C58.96&z=17")[0]==58.96;
    assert Sites.center("https://yandex.ru/maps/?ll=31.323%2C98.96&z=17")==null;
    assert Sites.center("https://example.com/")==null;
    double[] home=Sites.center("https://www.google.com/maps/place/X/@40.0,12.3,17z/data=!3d40.01!4d12.34");
    assert home[0]==40.01&&home[1]==12.34;
    assert Sites.center(Sites.search("44.1,-110.9"))[1]==-110.9;
    assert Sites.search("Дом & №1").endsWith("%D0%94%D0%BE%D0%BC+%26+%E2%84%961");
    assert Sites.url("pano",45,90,-40).endsWith("heading=320.0");
    assert Sites.provider("https://yandex.ru/maps/");
    assert !Sites.provider("https://www.google.com.elsewhere.org/maps/");
    System.out.println("PASS: URL conversion and bounds");
  }
}
