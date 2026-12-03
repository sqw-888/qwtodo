package com.project.platform.service;

import com.project.platform.entity.*;
import com.project.platform.mapper.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

@Service
public class GroupCollectionService {
    private final GroupOrderMapper groups;
    private final GroupCollectionMapper collections;
    public GroupCollectionService(GroupOrderMapper groups, GroupCollectionMapper collections) { this.groups = groups; this.collections = collections; }
    public record View(String imageDataUrl, LocalDateTime updatedAt) {}
    public View get(String id, Integer userId) {
        requireMember(groups.find(id), id, userId);
        GroupCollection collection = collections.find(id);
        return collection == null ? new View("", null) : new View("data:image/png;base64," + Base64.getEncoder().encodeToString(collection.getImagePng()), collection.getUpdatedAt());
    }
    @Transactional
    public View save(String id, Integer userId, MultipartFile file) {
        owner(groups.lock(id), id, userId);
        GroupCollection collection = new GroupCollection(); collection.setGroupId(id); collection.setImagePng(normalize(file));
        collections.save(collection); return get(id, userId);
    }
    @Transactional
    public View delete(String id, Integer userId) { owner(groups.lock(id), id, userId); collections.delete(id); return get(id, userId); }
    private void requireMember(GroupOrder group, String id, Integer userId) {
        if (group == null || groups.isMember(id, userId) == 0) throw new IllegalArgumentException("仅本单成员可以查看收款码");
    }
    private void owner(GroupOrder group, String id, Integer userId) {
        requireMember(group, id, userId);
        if (!group.getOwnerId().equals(userId)) throw new IllegalArgumentException("仅发起人可以设置收款码");
        if (!List.of("OPEN", "READY", "ORDERED").contains(group.getStatus())) throw new IllegalArgumentException("拼单已结束，不能更换收款码");
    }
    static byte[] normalize(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > 2 * 1024 * 1024) throw new IllegalArgumentException("请上传2MB以内的PNG或JPG收款码图片");
        try (var input = ImageIO.createImageInputStream(file.getInputStream())) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IllegalArgumentException("无法读取图片，请使用PNG或JPG");
            var reader = readers.next();
            try {
                reader.setInput(input);
                if (!reader.getFormatName().matches("(?i)png|jpe?g")) throw new IllegalArgumentException("仅支持PNG或JPG收款码图片");
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 100 || height < 100 || (long) width * height > 4_000_000) throw new IllegalArgumentException("图片尺寸需至少100像素且总像素不超过400万，请裁剪收款码区域");
                var image = reader.read(0);
                try (var output = new ByteArrayOutputStream()) {
                    ImageIO.write(image, "png", output); if (output.size() > 4 * 1024 * 1024) throw new IllegalArgumentException("图片处理后过大，请裁剪收款码区域");
                    return output.toByteArray();
                }
            } finally { reader.dispose(); }
        } catch (IllegalArgumentException error) { throw error; }
        catch (Exception error) { throw new IllegalArgumentException("收款码图片读取失败，请换一张清晰图片"); }
    }
}
