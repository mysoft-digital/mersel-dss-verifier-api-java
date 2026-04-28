package io.mersel.dss.verify.api.services.util;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

import org.springframework.web.multipart.MultipartFile;

/**
 * Bellekte tutulan bir XML metnini {@link MultipartFile} arayüzüne uyumlu hale getirir.
 *
 * <p>SBD zarfı içinden çıkarılan her UBL belgesi, mevcut
 * {@code AdvancedSignatureVerificationService.verifySignature(MultipartFile, ...)}
 * imzasına uygun bir {@code MultipartFile} ile beslenmek zorundadır. Bu
 * sınıf, gerçek bir HTTP yukleme olmaksızın bellekteki XML'i bu kontratla
 * sarmalamak için kullanılır.</p>
 */
public class StringMultipartFile implements MultipartFile {

    private final String name;
    private final String originalFilename;
    private final String contentType;
    private final byte[] content;

    /**
     * Yeni bir {@code StringMultipartFile} örneği oluşturur.
     *
     * @param name Form parametre adı (örn. "signedDocument")
     * @param originalFilename Orijinal dosya adı (uzantı imza tipinin tespiti için önemli)
     * @param contentType MIME tipi (örn. {@code application/xml})
     * @param xml Dosya içeriği (UTF-8 karşılığı olarak saklanır)
     */
    public StringMultipartFile(String name, String originalFilename, String contentType, String xml) {
        this.name = name;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.content = xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getOriginalFilename() {
        return originalFilename;
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public boolean isEmpty() {
        return content.length == 0;
    }

    @Override
    public long getSize() {
        return content.length;
    }

    @Override
    public byte[] getBytes() {
        return content;
    }

    @Override
    public InputStream getInputStream() {
        return new ByteArrayInputStream(content);
    }

    @Override
    public void transferTo(File dest) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            fos.write(content);
        }
    }
}

