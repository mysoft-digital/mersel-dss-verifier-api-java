package io.mersel.dss.verify.api.models;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * StandardBusinessDocument (SBD) zarfının ayrıştırılmış halini temsil eder.
 *
 * <p>GİB e-belge zarflarında ortak başlık bilgileri ile bir veya birden fazla
 * UBL belgesi bir arada taşınır. Bu sınıf zarfa ait
 * {@code InstanceIdentifier}, belge tipi ve UUID -&gt; ham XML eşlemesini
 * tutar.</p>
 *
 * <p>Belge XML değerleri DOM yeniden serileştirme yapılmadan, orijinal
 * byte akışından ham substring olarak alınır; bu sayede XAdES enveloped
 * imzanın canonical formu korunur.</p>
 */
public class StandardBusinessDocument {

    /** Zarfın InstanceIdentifier değeri */
    private String instanceIdentifier;

    /** SBD içindeki belge tipi (INVOICE, APPLICATIONRESPONSE vb.) */
    private String documentType;

    /** UUID -&gt; ham belge XML'i eşlemesi (zarftaki sıra korunur) */
    private Map<String, String> documentXmls = new LinkedHashMap<>();

    /**
     * Zarfın InstanceIdentifier değerini döner.
     *
     * @return Zarf InstanceIdentifier değeri
     */
    public String getInstanceIdentifier() {
        return instanceIdentifier;
    }

    /**
     * Zarfın InstanceIdentifier değerini ayarlar.
     *
     * @param instanceIdentifier Zarf InstanceIdentifier değeri
     */
    public void setInstanceIdentifier(String instanceIdentifier) {
        this.instanceIdentifier = instanceIdentifier;
    }

    /**
     * Zarftaki belge tipini döner.
     *
     * @return Belge tipi (örn. INVOICE, APPLICATIONRESPONSE)
     */
    public String getDocumentType() {
        return documentType;
    }

    /**
     * Zarftaki belge tipini ayarlar.
     *
     * @param documentType Belge tipi
     */
    public void setDocumentType(String documentType) {
        this.documentType = documentType;
    }

    /**
     * Zarf içindeki belgelerin UUID -&gt; ham XML eşlemesini döner.
     *
     * @return UUID anahtarlı, ham XML değerli ve sıra korumalı eşleme
     */
    public Map<String, String> getDocumentXmls() {
        return documentXmls;
    }

    /**
     * Zarf içindeki belgelerin UUID -&gt; ham XML eşlemesini ayarlar.
     *
     * @param documentXmls UUID anahtarlı belge XML eşlemesi
     */
    public void setDocumentXmls(Map<String, String> documentXmls) {
        this.documentXmls = documentXmls;
    }
}

