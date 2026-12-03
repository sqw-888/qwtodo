package com.project.platform.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.springframework.mock.web.MockMultipartFile;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class BillOcrServiceTest {
    @Test void rejectsNonImages() {
        assertThrows(IllegalArgumentException.class, () -> new BillOcrService().recognize(new MockMultipartFile("file", "x.png", "image/png", "not an image".getBytes())));
    }

    @Test @EnabledOnOs(OS.WINDOWS)
    void recognizesChineseReceiptWithBundledLocalModel() throws Exception {
        BufferedImage image = new BufferedImage(1200, 700, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE); graphics.fillRect(0, 0, 1200, 700);
        graphics.setColor(Color.BLACK); graphics.setFont(new Font("Microsoft YaHei", Font.PLAIN, 48));
        String[] lines = {"牛肉饭 ￥30.00", "鸡肉饭 ￥20.00", "满减优惠 -10.00", "配送费 ￥4.00", "实付 ￥44.00"};
        for (int i = 0; i < lines.length; i++) graphics.drawString(lines[i], 50, 90 + i * 100);
        graphics.dispose();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(); ImageIO.write(image, "png", bytes);
        var result = new BillOcrService().recognize(new MockMultipartFile("file", "receipt.png", "image/png", bytes.toByteArray()));
        assertTrue(result.text().contains("44.00"), result.text());
        assertNotNull(result.actualAmount(), result.text());
    }
}
