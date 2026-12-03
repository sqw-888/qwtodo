package com.project.platform.service;

import com.project.platform.entity.*;
import com.project.platform.mapper.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroupCollectionServiceTest {
    GroupOrderMapper groups; GroupCollectionMapper collections; GroupCollectionService service; GroupOrder group;
    @BeforeEach void setup() {
        groups = mock(GroupOrderMapper.class); collections = mock(GroupCollectionMapper.class); service = new GroupCollectionService(groups, collections);
        group = new GroupOrder(); group.setId("g"); group.setOwnerId(1); group.setStatus("OPEN");
        when(groups.find("g")).thenReturn(group); when(groups.lock("g")).thenReturn(group);
        when(groups.isMember("g", 1)).thenReturn(1); when(groups.isMember("g", 2)).thenReturn(1);
    }
    @Test void outsiderCannotReadImageEvenWhenKnowingGroupId() {
        assertThrows(IllegalArgumentException.class, () -> service.get("g", 9)); verifyNoInteractions(collections);
    }
    @Test void memberCanReadButOnlyOwnerCanReplaceOrDelete() {
        GroupCollection collection = new GroupCollection(); collection.setImagePng(new byte[]{1, 2, 3}); when(collections.find("g")).thenReturn(collection);
        assertTrue(service.get("g", 2).imageDataUrl().startsWith("data:image/png;base64,"));
        assertThrows(IllegalArgumentException.class, () -> service.save("g", 2, null));
        assertThrows(IllegalArgumentException.class, () -> service.delete("g", 2));
    }
    @Test void endedGroupRetainsReadAccessButCannotReplaceCollectionImage() {
        group.setStatus("COMPLETED"); assertThrows(IllegalArgumentException.class, () -> service.save("g", 1, null));
        assertThrows(IllegalArgumentException.class, () -> service.delete("g", 1)); assertEquals("", service.get("g", 2).imageDataUrl());
    }
    @Test void rejectsNonImageAndReencodesValidImageAsPng() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> GroupCollectionService.normalize(new MockMultipartFile("file", "bad.png", "image/png", "not an image".getBytes())));
        var image = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB); var output = new ByteArrayOutputStream(); javax.imageio.ImageIO.write(image, "png", output);
        byte[] normalized = GroupCollectionService.normalize(new MockMultipartFile("file", "fixture.png", "image/png", output.toByteArray()));
        assertNotNull(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(normalized)));
    }
}
