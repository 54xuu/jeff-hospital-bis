package com.jeff.bis.hospital.storage;

import com.jeff.bis.framework.common.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 医院 Logo 存储：文件头校验、大小限制、读取与删除。
 */
class HospitalLogoStorageTest {

    private static final byte[] PNG = new byte[]{
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01
    };

    @TempDir
    Path tempDir;

    @Test
    void savesAndLoadsPngByHospitalId() {
        HospitalLogoStorage storage = new HospitalLogoStorage(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", PNG);

        HospitalLogoStorage.StoredLogo stored = storage.save(10L, file);
        HospitalLogoStorage.LogoFile loaded = storage.load(10L);

        assertThat(stored.publicUrl()).isEqualTo("/api/public/hospital-logo/10");
        assertThat(loaded).isNotNull();
        assertThat(loaded.contentType()).isEqualTo("image/png");
        assertThat(loaded.content()).isEqualTo(PNG);
    }

    @Test
    void rejectsNonImageContentEvenWithImageExtension() {
        HospitalLogoStorage storage = new HospitalLogoStorage(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png",
                "not-an-image".getBytes());

        assertThatThrownBy(() -> storage.save(10L, file))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("PNG、JPG、WEBP");
    }

    @Test
    void rejectsOversizedFile() {
        HospitalLogoStorage storage = new HospitalLogoStorage(tempDir.toString());
        byte[] oversized = new byte[2 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, oversized, 0, PNG.length);
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", oversized);

        assertThatThrownBy(() -> storage.save(10L, file))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("2MB");
    }

    @Test
    void deleteRemovesUploadedLogo() {
        HospitalLogoStorage storage = new HospitalLogoStorage(tempDir.toString());
        storage.save(10L, new MockMultipartFile("file", "logo.png", "image/png", PNG));

        storage.delete(10L);

        assertThat(storage.load(10L)).isNull();
    }
}
