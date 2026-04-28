package io.mersel.dss.verify.api.models;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * StandardBusinessDocument (SBD) zarfı içindeki tek bir belgenin
 * doğrulama sonucunu temsil eder.
 *
 * <p>Her zarf birden fazla UBL belgesi (Invoice, ApplicationResponse,
 * DespatchAdvice vb.) içerebilir. Bu sınıf bir belgeye ait UUID,
 * tip bilgisi ve imza doğrulama detaylarını taşır.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EnvelopeDocumentResult {

    /** UBL dokümanının UUID değeri */
    private String uuid;

    /** SBD içindeki DocumentType (INVOICE, APPLICATIONRESPONSE vb.) */
    private String documentType;

    /** Zarfın (SBD) InstanceIdentifier değeri */
    private String envelopeInstanceIdentifier;

    /** Bu belgeye ait imza doğrulama sonucu */
    private VerificationResult verification;

    /**
     * UBL belgesinin UUID değerini döner.
     *
     * @return Belge UUID değeri (UUID elementi yoksa ID değeri olabilir)
     */
    public String getUUID() {
        return uuid;
    }

    /**
     * UBL belgesinin UUID değerini ayarlar.
     *
     * @param uuid Belgenin benzersiz tanımlayıcısı
     */
    public void setUUID(String uuid) {
        this.uuid = uuid;
    }

    /**
     * SBD zarfında belirtilen belge tipini döner.
     *
     * @return Belge tipi (örn. INVOICE, APPLICATIONRESPONSE)
     */
    public String getDocumentType() {
        return documentType;
    }

    /**
     * Belge tipini ayarlar.
     *
     * @param documentType SBD ElementType değeri
     */
    public void setDocumentType(String documentType) {
        this.documentType = documentType;
    }

    /**
     * Belgenin ait olduğu zarfın InstanceIdentifier değerini döner.
     *
     * @return Zarf InstanceIdentifier değeri
     */
    public String getEnvelopeInstanceIdentifier() {
        return envelopeInstanceIdentifier;
    }

    /**
     * Belgenin ait olduğu zarfın InstanceIdentifier değerini ayarlar.
     *
     * @param envelopeInstanceIdentifier Zarf InstanceIdentifier değeri
     */
    public void setEnvelopeInstanceIdentifier(String envelopeInstanceIdentifier) {
        this.envelopeInstanceIdentifier = envelopeInstanceIdentifier;
    }

    /**
     * Bu belgeye ait imza doğrulama sonucunu döner.
     *
     * @return İmza doğrulama sonucu
     */
    public VerificationResult getVerification() {
        return verification;
    }

    /**
     * Bu belgeye ait imza doğrulama sonucunu ayarlar.
     *
     * @param verification İmza doğrulama sonucu
     */
    public void setVerification(VerificationResult verification) {
        this.verification = verification;
    }
}

