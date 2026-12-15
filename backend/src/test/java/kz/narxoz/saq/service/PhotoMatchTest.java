package kz.narxoz.saq.service;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class PhotoMatchTest {
    private BufferedImage picture(int scale, int exposure, int seed) {
        var image = new BufferedImage(90*scale, 80*scale, BufferedImage.TYPE_INT_RGB);
        var random = new java.util.Random(seed);
        for (int y=0; y<8; y++) for (int x=0; x<9; x++) {
            int gray = random.nextInt(210) + exposure;
            for (int j=0; j<10*scale; j++) for (int i=0; i<10*scale; i++)
                image.setRGB(x*10*scale+i, y*10*scale+j, gray*0x010101);
        }
        return image;
    }

    @Test void comparesContentAcrossSizeAndBrightnessChanges() {
        var hash = PhotoMatch.hash(picture(1,0,11)).orElseThrow();
        assertThat(PhotoMatch.matches(hash, "abcdef " + PhotoMatch.hash(picture(2,20,11)).orElseThrow())).isTrue();
        assertThat(PhotoMatch.matches(hash, PhotoMatch.hash(picture(1,0,13)).orElseThrow())).isFalse();
        assertThat(PhotoMatch.hash(new BufferedImage(90,80,BufferedImage.TYPE_INT_RGB))).isEmpty();
    }
    @Test void ignoresUntrustedSources() {
        assertThat(PhotoMatch.download("https://kolesa-photos.kcdn.online.example.org/a.jpg")).isEmpty();
        assertThat(PhotoMatch.download("http://localhost/photo")).isEmpty();
    }
}
