package de.gammaproduction.freevideowall;
import java.io.*;
import java.util.*;

public class PlaylistTest {
    private static List<Playlist.Entry> parse(String text) throws IOException {
        return Playlist.parse(new ByteArrayInputStream(text.getBytes("UTF-8")));
    }

    public static void main(String[] args) throws Exception {
        List<Playlist.Entry> list = parse("\uFEFF#EXTM3U\r\n#EXTINF:-1,Film\r\n#EXT-X-FADE:0\r\n" +
            "videos\\Film.MP4\r\n#EXTINF:2.5,Bild\n#EXT-X-FADE:0.25\n./bilder/Schön.jpg\n" +
            "ext1:/foo.png\n#EXTINF:4,X\n/Clip.mkv\n");
        assert list.size() == 4;
        assert list.get(0).path.equals("videos/Film.MP4");
        assert list.get(0).duration == 0 && !list.get(0).image && list.get(0).fade == 0;
        assert list.get(1).path.equals("bilder/Schön.jpg") && list.get(1).duration == 2500;
        assert list.get(1).image && list.get(1).fade == 250;
        assert list.get(2).path.equals("foo.png") && list.get(2).duration == 10000;
        assert list.get(2).fade == 1500 && list.get(3).duration == 4000;
        assert parse("https://foo/bar.mp4\n../bad.ts\nfoo/../x.jpg\nC:/x.png\n//srv/a.jpg\nlist.txt").isEmpty();
        list = parse("#EXTINF:2,X\ninvalid.wav\n#EXT-X-FADE:999\nfile.m4v\n#EXTINF:NaN\nphoto.jpeg");
        assert list.get(0).duration == 0 && list.get(0).fade == 10000;
        assert list.get(1).duration == 10000 && list.get(1).fade == 1500;
        for (String file : args) {
            List<Playlist.Entry> sample = Playlist.parse(new FileInputStream(file));
            assert !sample.isEmpty() : file;
            System.out.println(file + " -> " + sample.size() + " entries");
        }
        System.out.println("Playlist tests passed");
    }
}
