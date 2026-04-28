package io.mersel.dss.verify.api.services.util;

import org.bouncycastle.asn1.ASN1InputStream;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.ASN1Sequence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ECDSA imza formatı dönüştürücü
 * 
 * Türkiye'deki bazı e-imza sistemleri ECDSA imzalarını DER (ASN.1) formatında üretiyor.
 * XML-DSig standardı (RFC 4050) IEEE P1363 formatı bekler.
 * Bu sınıf DER formatındaki imzaları P1363 formatına dönüştürür.
 */
public class EcdsaSignatureConverter {

    private static final Logger logger = LoggerFactory.getLogger(EcdsaSignatureConverter.class);

    private static final String DS_NAMESPACE = "http://www.w3.org/2000/09/xmldsig#";
    private static final String ECDSA_SHA384_URI = "http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha384";
    private static final String ECDSA_SHA256_URI = "http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha256";
    private static final String ECDSA_SHA512_URI = "http://www.w3.org/2001/04/xmldsig-more#ecdsa-sha512";

    /**
     * XML dokümanındaki ECDSA imzalarını DER'den P1363 formatına dönüştürür.
     *
     * Kritik: DOM re-serialization yapılmaz. Sadece SignatureValue içeriği
     * raw string üzerinde hedefli değiştirme ile güncellenir. Bu sayede
     * XAdES canonical form korunur.
     *
     * @param xmlBytes Orijinal XML byte array
     * @return Dönüştürülmüş XML byte array (veya değişiklik gerekmiyorsa orijinal)
     */
    public static byte[] convertEcdsaSignatures(byte[] xmlBytes) {
        try {
            // DOM sadece analiz için kullanılır - XXE korumalı
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(xmlBytes));

            String xmlString = new String(xmlBytes, StandardCharsets.UTF_8);
            boolean modified = false;

            // Tüm Signature elementlerini bul
            NodeList signatures = doc.getElementsByTagNameNS(DS_NAMESPACE, "Signature");

            for (int i = 0; i < signatures.getLength(); i++) {
                Element signature = (Element) signatures.item(i);

                // SignatureMethod'u kontrol et
                NodeList signatureMethods = signature.getElementsByTagNameNS(DS_NAMESPACE, "SignatureMethod");
                if (signatureMethods.getLength() == 0) continue;

                Element signatureMethod = (Element) signatureMethods.item(0);
                String algorithm = signatureMethod.getAttribute("Algorithm");

                // ECDSA algoritması mı?
                int keySize = getKeySizeForAlgorithm(algorithm);
                if (keySize == 0) continue;

                // SignatureValue'yu bul
                NodeList signatureValues = signature.getElementsByTagNameNS(DS_NAMESPACE, "SignatureValue");
                if (signatureValues.getLength() == 0) continue;

                Element signatureValue = (Element) signatureValues.item(0);
                String oldBase64Stripped = signatureValue.getTextContent().replaceAll("\\s+", "");

                try {
                    byte[] sigBytes = Base64.getDecoder().decode(oldBase64Stripped);

                    // DER formatında mı kontrol et
                    if (isDerFormat(sigBytes)) {
                        // DER'den P1363'e dönüştür
                        byte[] p1363Bytes = convertDerToP1363(sigBytes, keySize);
                        String newBase64 = Base64.getEncoder().encodeToString(p1363Bytes);

                        // DOM re-serialization yerine raw string'de sadece SignatureValue içeriğini değiştir
                        xmlString = replaceSignatureValueContent(xmlString, oldBase64Stripped, newBase64);

                        logger.info("ECDSA imzası DER formatından P1363'e dönüştürüldü. Algoritma={}, DER={} byte, P1363={} byte",
                                algorithm, sigBytes.length, p1363Bytes.length);
                        modified = true;
                    }
                } catch (Exception e) {
                    logger.warn("SignatureValue işlenirken hata oluştu: {}", e.getMessage());
                }
            }

            if (modified) {
                return xmlString.getBytes(StandardCharsets.UTF_8);
            }

            return xmlBytes;

        } catch (Exception e) {
            logger.warn("ECDSA dönüşümü için XML işlenemedi: {}", e.getMessage());
            return xmlBytes;
        }
    }

    /**
     * Raw XML string'de belirli bir SignatureValue içeriğini değiştirir.
     * DOM re-serialization yapmaz; canonical form korunur.
     *
     * @param xmlString  Orijinal XML string
     * @param oldBase64  Değiştirilecek base64 değeri (whitespace stripped)
     * @param newBase64  Yeni base64 değeri
     * @return Güncellenmiş XML string
     */
    static String replaceSignatureValueContent(String xmlString, String oldBase64, String newBase64) {
        // <*:SignatureValue ...> ... </*:SignatureValue> pattern'ini eşleştir
        Pattern pattern = Pattern.compile(
                "(<(?:[\\w]+:)?SignatureValue(?:[^>]*)>)([\\s\\S]*?)(</(?:[\\w]+:)?SignatureValue>)");
        Matcher matcher = pattern.matcher(xmlString);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            String openTag = matcher.group(1);
            String content = matcher.group(2);
            String closeTag = matcher.group(3);

            if (content.replaceAll("\\s+", "").equals(oldBase64)) {
                matcher.appendReplacement(sb,
                        Matcher.quoteReplacement(openTag + newBase64 + closeTag));
            } else {
                matcher.appendReplacement(sb,
                        Matcher.quoteReplacement(openTag + content + closeTag));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * Algoritma URI'sine göre anahtar boyutunu döndürür.
     *
     * @param algorithm XML-DSig SignatureMethod algoritma URI'si
     * @return Anahtar boyutu (P-256 için 32, P-384 için 48, P-521 için 66);
     *         desteklenmeyen veya ECDSA olmayan algoritmalar için {@code 0}
     */
    private static int getKeySizeForAlgorithm(String algorithm) {
        if (algorithm == null) return 0;
        
        if (algorithm.equals(ECDSA_SHA384_URI)) {
            return 48; // P-384 curve
        } else if (algorithm.equals(ECDSA_SHA256_URI)) {
            return 32; // P-256 curve
        } else if (algorithm.equals(ECDSA_SHA512_URI)) {
            return 66; // P-521 curve
        }
        return 0;
    }

    /**
     * Verilen byte array'in DER (ASN.1) formatlı bir ECDSA imzası olup
     * olmadığını sezgisel olarak kontrol eder.
     *
     * <p>DER kodlaması daima {@code 0x30} (SEQUENCE) ile başladığı için,
     * IEEE P1363 ham (r||s) formatından ayırt edilebilir; P1363 geçerli
     * imzaların {@code 0x30} byte ile başlama olasılığı ihmal edilebilir
     * düzeydedir.</p>
     *
     * @param signature İmza byte dizisi
     * @return DER formatında görünüyorsa {@code true}
     */
    public static boolean isDerFormat(byte[] signature) {
        // DER formatı 0x30 (SEQUENCE) ile başlar
        return signature != null && signature.length > 2 && signature[0] == 0x30;
    }

    /**
     * ECDSA imza byte'larını DER formatından IEEE P1363 formatına dönüştürür.
     *
     * <p>DER format: {@code SEQUENCE { INTEGER r, INTEGER s }}<br>
     * P1363 format: {@code r || s} (her biri {@code keySize} byte;
     * gerekirse sol taraf sıfırla doldurulur)</p>
     *
     * @param derSignature DER kodlu imza byte dizisi
     * @param keySize Hedef eğriye göre her bileşenin sabit byte boyutu
     *                (P-256 için 32, P-384 için 48, P-521 için 66)
     * @return P1363 formatında imza byte dizisi (uzunluğu {@code keySize * 2})
     * @throws Exception ASN.1 ayrıştırma başarısız olursa
     */
    public static byte[] convertDerToP1363(byte[] derSignature, int keySize) throws Exception {
        try (ASN1InputStream asn1 = new ASN1InputStream(derSignature)) {
            ASN1Sequence seq = (ASN1Sequence) asn1.readObject();
            
            BigInteger r = ((ASN1Integer) seq.getObjectAt(0)).getValue();
            BigInteger s = ((ASN1Integer) seq.getObjectAt(1)).getValue();
            
            byte[] result = new byte[keySize * 2];
            
            // r değerini kopyala
            byte[] rBytes = r.toByteArray();
            copyIntegerToFixedArray(rBytes, result, 0, keySize);
            
            // s değerini kopyala
            byte[] sBytes = s.toByteArray();
            copyIntegerToFixedArray(sBytes, result, keySize, keySize);
            
            return result;
        }
    }

    /**
     * BigInteger byte array'ini sabit boyutlu hedef array'e sağa hizalı kopyalar.
     *
     * <p>{@link java.math.BigInteger} pozitif sayıları işaret biti için
     * leading zero ile temsil edebilir; bu durumda bu byte atlanır. Hedef
     * array içindeki ilgili pencerede sağa hizalanarak yazılır.</p>
     *
     * @param src Kaynağı oluşturan BigInteger byte dizisi
     * @param dest Hedef sabit boyutlu byte dizisi
     * @param destOffset Hedef dizide yazma penceresinin başlangıcı
     * @param length Pencere boyutu ({@code keySize})
     */
    private static void copyIntegerToFixedArray(byte[] src, byte[] dest, int destOffset, int length) {
        int srcOffset = 0;
        int srcLength = src.length;
        
        // Leading zero varsa atla
        if (srcLength > length && src[0] == 0) {
            srcOffset = 1;
            srcLength--;
        }
        
        // Hedef array'de sağa hizala
        int copyLength = Math.min(srcLength, length);
        int destStart = destOffset + length - copyLength;
        
        System.arraycopy(src, srcOffset, dest, destStart, copyLength);
    }
}
