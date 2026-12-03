package com.project.platform.service;

import com.project.platform.vo.GroupBillView;
import net.sourceforge.tess4j.Tesseract;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.Semaphore;

/** 本机OCR：截图不发送第三方、不公开存储，复用项目已包含的中文和英文模型。 */
@Service
public class BillOcrService {
    private final Semaphore slots = new Semaphore(1);
    private volatile Path dataPath;

    public GroupBillView.Recognition recognize(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > 8 * 1024 * 1024) throw new IllegalArgumentException("请上传8MB以内的PNG或JPG订单截图");
        if (!slots.tryAcquire()) throw new IllegalArgumentException("正在识别另一张截图，请稍后重试");
        try (var input = ImageIO.createImageInputStream(file.getInputStream())) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IllegalArgumentException("无法读取图片，请选择PNG或JPG截图");
            var reader = readers.next();
            BufferedImage image;
            try {
                reader.setInput(input);
                if (!reader.getFormatName().matches("(?i)png|jpe?g")) throw new IllegalArgumentException("仅支持PNG或JPG截图");
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 100 || height < 100 || (long) width * height > 20_000_000) throw new IllegalArgumentException("图片太小或分辨率过大，请裁剪到商品明细和金额区域");
                image = reader.read(0);
            } finally { reader.dispose(); }
            double scale = Math.min(2, Math.max(1, 1400.0 / image.getWidth()));
            if ((long) (image.getWidth() * scale) * (image.getHeight() * scale) > 20_000_000) scale = 1;
            BufferedImage normalized = new BufferedImage((int) (image.getWidth() * scale), (int) (image.getHeight() * scale), BufferedImage.TYPE_BYTE_GRAY);
            Graphics2D graphics = normalized.createGraphics();
            graphics.setColor(Color.WHITE); graphics.fillRect(0, 0, normalized.getWidth(), normalized.getHeight());
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(image, 0, 0, normalized.getWidth(), normalized.getHeight(), null); graphics.dispose();
            Tesseract engine = new Tesseract();
            engine.setDatapath(models().toString()); engine.setLanguage("chi_sim+eng"); engine.setPageSegMode(6);
            engine.setTessVariable("user_defined_dpi", "300");
            String text = engine.doOCR(normalized).trim();
            if (text.isBlank()) throw new IllegalArgumentException("未识别到文字，请上传清晰订单截图，或编辑金额后发布");
            return BillTextParser.parse(text.length() > 20000 ? text.substring(0, 20000) : text);
        } catch (IllegalArgumentException error) { throw error; }
        catch (LinkageError error) { throw new IllegalArgumentException("本机OCR组件无法加载，请联系管理员检查识别环境；仍可编辑金额"); }
        catch (Exception error) { throw new IllegalArgumentException("截图识别失败，请换一张清晰的截图，或编辑识别结果"); }
        finally { slots.release(); }
    }

    private synchronized Path models() throws IOException {
        if (dataPath != null) return dataPath;
        Path folder = Files.createTempDirectory("campus-bill-ocr-");
        folder.toFile().deleteOnExit();
        for (String language : new String[]{"chi_sim", "eng"}) {
            Path target = folder.resolve(language + ".traineddata");
            try (InputStream input = new ClassPathResource("tessdata/" + language + ".traineddata").getInputStream()) {
                Files.copy(input, target);
            }
            target.toFile().deleteOnExit();
        }
        dataPath = folder;
        return folder;
    }
}
