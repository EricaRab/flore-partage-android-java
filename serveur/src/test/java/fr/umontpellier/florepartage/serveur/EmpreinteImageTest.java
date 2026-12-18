package fr.umontpellier.florepartage.serveur;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.*;

public class EmpreinteImageTest {

    private static BufferedImage damier() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        Graphics2D dessin = image.createGraphics();
        try {
            dessin.setColor(new Color(220, 80, 40));
            dessin.fillRect(0, 0, 32, 64);
            dessin.setColor(new Color(30, 140, 220));
            dessin.fillRect(32, 0, 32, 64);
        } finally {
            dessin.dispose();
        }
        return image;
    }

    @Test void imageUniformeNonInformative() {
        BufferedImage uniforme = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        EmpreinteImage empreinte = EmpreinteImage.calculer(uniforme);
        assertFalse(empreinte.estInformative());
        assertEquals(0, empreinte.similarite(EmpreinteImage.calculer(damier())));
    }

    @Test void memeImageParfaiteEtImagesDifferentesEloignees() {
        EmpreinteImage a = EmpreinteImage.calculer(damier());
        EmpreinteImage b = EmpreinteImage.calculer(damier());
        assertTrue(a.estInformative());
        assertEquals(1.0, a.similarite(b), 1e-9);

        BufferedImage autre = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        Graphics2D dessin = autre.createGraphics();
        try {
            dessin.setColor(Color.BLACK);
            dessin.fillRect(0, 0, 64, 64);
            dessin.setColor(Color.WHITE);
            dessin.fillRect(0, 0, 64, 32);
        } finally {
            dessin.dispose();
        }
        double similarite = a.similarite(EmpreinteImage.calculer(autre));
        assertTrue(similarite < EmpreinteImage.SEUIL, "Similarité inattendue : " + similarite);
    }
}
