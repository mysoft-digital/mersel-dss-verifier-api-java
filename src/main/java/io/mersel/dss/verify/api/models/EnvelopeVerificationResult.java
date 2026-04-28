package io.mersel.dss.verify.api.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.ArrayList;
import java.util.List;

/**
 * StandardBusinessDocument (SBD) zarfının bütüncül doğrulama sonucunu temsil eder.
 *
 * <p>Bir zarf içindeki her belge için ayrı bir {@link EnvelopeDocumentResult}
 * üretilir; {@code valid} alanı yalnızca tüm belgeler geçerli ise
 * {@code true} olur.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EnvelopeVerificationResult {

    /**
     * Zarfın genel doğrulama sonucu:
     * - true  => tüm belgelerin verification.valid = true
     * - false => en az bir belgenin verification.valid = false
     */
    private boolean valid;

    /**
     * Zarf içindeki her belge için detaylı doğrulama sonuçları
     */
    private List<EnvelopeDocumentResult> documents = new ArrayList<>();

    /**
     * Zarfın genel doğrulama sonucunu döner.
     *
     * @return Tüm belgeler geçerliyse {@code true}, aksi halde {@code false}
     */
    public boolean isValid() {
        return valid;
    }

    /**
     * Zarfın genel doğrulama sonucunu ayarlar.
     *
     * @param valid Genel doğrulama sonucu
     */
    public void setValid(boolean valid) {
        this.valid = valid;
    }

    /**
     * Zarf içindeki belgelerin doğrulama sonuçlarını döner.
     *
     * @return Belge bazlı doğrulama sonuçları listesi
     */
    public List<EnvelopeDocumentResult> getDocuments() {
        return documents;
    }

    /**
     * Belge bazlı doğrulama sonuçlarını ayarlar.
     *
     * @param documents Belge sonuçları listesi
     */
    public void setDocuments(List<EnvelopeDocumentResult> documents) {
        this.documents = documents;
    }
}


