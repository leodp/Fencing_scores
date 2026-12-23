package com.fencing.scores.desktop.rounds;

import com.fencing.scores.core.io.QrPayloadCodec;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.NotFoundException;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.HybridBinarizer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

public final class RoundQrService {
    private RoundQrService() {}

    public static BufferedImage generate(RoundSession session, int size) throws Exception {
        return generatePayload(session.toQrText(), size);
    }

    public static BufferedImage generatePayload(String text, int size) throws Exception {
        String payload = QrPayloadCodec.encode(text);
        return MatrixToImageWriter.toBufferedImage(
                new MultiFormatWriter().encode(
                        payload, BarcodeFormat.QR_CODE, size, size));
    }

    public static String decode(Path image) throws Exception {
        BufferedImage bufferedImage = ImageIO.read(image.toFile());
        if (bufferedImage == null) throw new IOException("Unsupported image format.");
        return decode(bufferedImage);
    }

    public static String decode(BufferedImage bufferedImage) throws Exception {
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(
                new BufferedImageLuminanceSource(bufferedImage)));
        MultiFormatReader reader = new MultiFormatReader();
        Map<DecodeHintType, Object> hints = Map.of(
                DecodeHintType.TRY_HARDER, Boolean.TRUE);
        String payload = reader.decode(bitmap, hints).getText();
        return QrPayloadCodec.decode(payload);
    }

    public static String tryDecode(BufferedImage bufferedImage) {
        try {
            return decode(bufferedImage);
        } catch (NotFoundException ignored) {
            return null;
        } catch (Exception ignored) {
            return null;
        }
    }
}
