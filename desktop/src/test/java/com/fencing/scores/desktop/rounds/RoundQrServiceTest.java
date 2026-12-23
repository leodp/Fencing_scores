package com.fencing.scores.desktop.rounds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.assertNull;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

class RoundQrServiceTest {
    @Test
    void qrRoundTripsAndroidRoundPayload() throws Exception {
        RoundSession session = new RoundSession();
        session.setName(0, "Alice");
        session.setName(1, "Bob");
        session.recordBout(0, 1, 15, 9);

        BufferedImage qr = RoundQrService.generate(session, 700);
        Path file = Files.createTempFile("round-qr", ".png");
        try {
            ImageIO.write(qr, "png", file.toFile());
            String decoded = RoundQrService.decode(file);
            assertTrue(decoded.startsWith("ROUND_DATA\n10\n"));

            RoundSession restored = new RoundSession();
            restored.loadQrText(decoded);
            assertEquals("Alice", restored.names()[0]);
            assertEquals(15, restored.score(0, 1));
            assertEquals(9, restored.score(1, 0));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void invalidImageDoesNotProducePayload() {
        BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        assertNull(RoundQrService.tryDecode(image));
    }
}
