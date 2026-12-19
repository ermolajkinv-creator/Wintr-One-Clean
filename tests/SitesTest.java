package dev.wintr.explore;
public class SitesTest {
  public static void main(String[] args) {
    for(String kind:new String[]{"google","pano","yandex","street"}){
        double[] a=Sites.center(Sites.url(kind,-33.5,151.0,-90));
        assert a!=null&&a[0]==-33.5&&a[1]==151.0;
    }
    assert Sites.center("https://www.google.com/maps/@43.876,-73.987,16z")[1]==-73.987;
    assert Sites.center("https://yandex.ru/maps/?ll=31.323%2C58.96&z=17")[0]==58.96;
    assert Sites.center("https://yandex.ru/maps/?ll=31.323%2C98.96&z=17")==null;
    assert Sites.center("https://example.com/")==null;
    assert Sites.provider("https://yandex.ru/maps/");
    assert !Sites.provider("https://www.google.com.elsewhere.org/maps/");
    System.out.println("PASS: URL conversion and bounds");
  }
}
