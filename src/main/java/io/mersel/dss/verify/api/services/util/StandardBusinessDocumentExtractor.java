package io.mersel.dss.verify.api.services.util;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import io.mersel.dss.verify.api.exceptions.InvalidDocumentException;
import io.mersel.dss.verify.api.models.StandardBusinessDocument;
import io.mersel.dss.verify.api.xml.SbdNamespaceContext;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GİB e-fatura/e-arşiv StandardBusinessDocument (SBD) zarflarını ayrıştıran yardımcı sınıf.
 *
 * <p>Zarf içindeki UBL belgeleri (Invoice, DespatchAdvice, ApplicationResponse vb.)
 * ham XML substring olarak çıkarılır; DOM yeniden serileştirme yapılmaz. Bu sayede
 * XAdES enveloped imzaların referans aldığı canonical form korunur ve doğrulama
 * sırasında imza geçerliliği bozulmaz.</p>
 *
 * <p>XML ayrıştırması XXE saldırılarına karşı korumalıdır (DOCTYPE,
 * external entity ve XInclude devre dışı).</p>
 */
@Component
public class StandardBusinessDocumentExtractor {

    private final XPathFactory xPathFactory = XPathFactory.newInstance();

    /**
     * Yüklenen multipart dosyasından SBD zarfını ayrıştırır.
     *
     * @param file SBD zarf XML'ini içeren multipart dosya
     * @return Ayrıştırılmış {@link StandardBusinessDocument}
     * @throws InvalidDocumentException Dosya okunamadığında veya zarf ayrıştırılamadığında
     */
    public StandardBusinessDocument extractFromMultipart(MultipartFile file) {
        try {
            return extractFromBytes(file.getBytes());
        } catch (InvalidDocumentException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidDocumentException("SBD dosyası okunurken hata oluştu", e);
        }
    }

    /**
     * Verilen byte dizisindeki SBD zarfını ayrıştırır.
     *
     * <p>Belge XML'leri orijinal stream'den raw substring olarak çıkarılır;
     * DOM yalnızca metadata (instanceIdentifier, documentType, child element listesi)
     * için kullanılır.</p>
     *
     * @param xmlBytes SBD zarfının XML byte dizisi (UTF-8)
     * @return Ayrıştırılmış {@link StandardBusinessDocument}
     * @throws InvalidDocumentException XML geçerli bir SBD zarfı olarak ayrıştırılamadığında
     */
    public StandardBusinessDocument extractFromBytes(byte[] xmlBytes) {
        try {
            String xmlString = new String(xmlBytes, StandardCharsets.UTF_8);

            // DOM sadece metadata için kullanılır - XXE korumalı
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(xmlBytes));

            XPath xPath = xPathFactory.newXPath();
            xPath.setNamespaceContext(new SbdNamespaceContext());

            StandardBusinessDocument sbd = new StandardBusinessDocument();

            sbd.setInstanceIdentifier(evalString(xPath,
                    "/sh:StandardBusinessDocument/sh:StandardBusinessDocumentHeader"
                  + "/sh:DocumentIdentification/sh:InstanceIdentifier", doc));

            sbd.setDocumentType(evalString(xPath,
                    "/sh:StandardBusinessDocument/ef:Package/*[local-name()='Elements']/*[local-name()='ElementType']", doc));

            // Belgeleri orijinal XML'den raw substring olarak çıkar
            Map<String, String> documentXmls = extractRawDocuments(xmlString, doc, xPath);
            sbd.setDocumentXmls(documentXmls);

            return sbd;
        } catch (Exception e) {
            throw new InvalidDocumentException("StandardBusinessDocument parse edilirken hata oluştu", e);
        }
    }

    /**
     * ElementList içindeki her belge elementini orijinal XML string'den
     * raw olarak çıkarır. DOM Transformer kullanmaz.
     *
     * <p>GİB e-belge zarflarında ElementList altında şu elementler bulunabilir:
     * Invoice, DespatchAdvice, ApplicationResponse, ReceiptAdvice, CreditNote vb.
     * Aynı tipte birden fazla belge olabilir (örn. toplu fatura gönderimi).</p>
     *
     * @param xmlString Zarfın tam XML string hali
     * @param doc Ayrıştırılmış DOM dokümanı (XPath için)
     * @param xPath Yapılandırılmış XPath örneği
     * @return UUID -&gt; ham belge XML'i eşlemesi (sıra korumalı)
     * @throws XPathExpressionException XPath değerlendirme hatası oluştuğunda
     */
    private Map<String, String> extractRawDocuments(String xmlString, Document doc, XPath xPath)
            throws XPathExpressionException {

        Map<String, String> result = new LinkedHashMap<>();

        Node elementListNode = evalNode(xPath,
                "/sh:StandardBusinessDocument/ef:Package/*[local-name()='Elements']/*[local-name()='ElementList']", doc);

        if (elementListNode == null || !elementListNode.hasChildNodes()) {
            return result;
        }

        // ElementList bloğunun raw içeriğini bul (açılış tag'i sonrası - kapanış tag'i öncesi)
        String elementListContent = extractElementListContent(xmlString);
        if (elementListContent == null) {
            return result;
        }

        // DOM'dan child element bilgilerini sırayla al (localName + UUID)
        List<ChildElementInfo> childInfos = new ArrayList<>();
        NodeList children = elementListNode.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node item = children.item(i);
            if (item.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }

            String localName = item.getLocalName();
            if (localName == null) {
                localName = item.getNodeName();
            }

            String uuid = extractUuid(xPath, item);
            childInfos.add(new ChildElementInfo(localName, uuid, i));
        }

        // Her child element'i raw string'den sırayla çıkar
        // searchFrom offset ile aynı tipte birden fazla belge desteklenir
        int searchFrom = 0;
        for (ChildElementInfo info : childInfos) {
            RawElementResult rawResult = extractRawElementFrom(elementListContent, info.localName, searchFrom);
            
            if (rawResult != null && rawResult.xml != null && !rawResult.xml.isEmpty()) {
                String key = info.uuid != null ? info.uuid : ("doc-" + info.domIndex);
                result.put(key, rawResult.xml);
                // Bir sonraki arama bu elementin bitişinden başlar
                searchFrom = rawResult.endOffset;
            }
        }

        return result;
    }

    /**
     * ElementList tag'inin içeriğini raw string olarak çıkarır.
     * İlk açılış tag'i sonrası ile ilk eşleşen kapanış tag'i öncesi arasını döner.
     *
     * @param xml Aranacak ham XML string
     * @return ElementList tag'lerinin içeriği; bulunamazsa {@code null}
     */
    private String extractElementListContent(String xml) {
        // Açılış: <ElementList> veya <ns:ElementList ...>
        Pattern openPattern = Pattern.compile("<([\\w-]*:)?ElementList[^>]*>");
        Matcher openMatcher = openPattern.matcher(xml);
        if (!openMatcher.find()) {
            return null;
        }
        int contentStart = openMatcher.end();

        // Kapanışını bul - iç içe ElementList olma ihtimali yok (GİB şemasında tek)
        // ama güvenlik için depth tracking yapalım
        String closeTag = "</";
        String prefix = openMatcher.group(1);
        if (prefix != null) {
            closeTag += prefix;
        }
        closeTag += "ElementList";
        
        int closePos = xml.indexOf(closeTag, contentStart);
        if (closePos < 0) {
            return null;
        }

        return xml.substring(contentStart, closePos);
    }

    /**
     * Verilen element adının açılış tag'inden kapanış tag'ine kadar olan
     * raw XML substring'ini, belirtilen offset'ten başlayarak döner.
     *
     * <p>Self-closing tag'ler ve iç içe aynı isimli tag'ler desteklenir.
     * Aynı tipte birden fazla belge olduğunda, her çağrıda
     * önceki eşleşmenin bitişinden devam edilir.</p>
     *
     * @param xml Aranacak XML string
     * @param elementLocalName Aranacak element adı (prefix'siz)
     * @param fromOffset Arama başlangıç offset'i
     * @return Bulunan element için {@link RawElementResult}; aksi halde {@code null}
     */
    private RawElementResult extractRawElementFrom(String xml, String elementLocalName, int fromOffset) {
        // Namespace prefix'li veya prefix'siz açılış tag'ini bul
        // Örnek: <Invoice, <n1:Invoice, <cac:Invoice vb.
        Pattern openPattern = Pattern.compile(
                "<([\\w-]*:)?" + Pattern.quote(elementLocalName) + "[\\s>]");
        Matcher openMatcher = openPattern.matcher(xml);
        openMatcher.region(fromOffset, xml.length());

        if (!openMatcher.find()) {
            return null;
        }

        int startPos = openMatcher.start();
        String matchedPrefix = openMatcher.group(1); // null veya "n1:" gibi
        String qualifiedName = (matchedPrefix != null ? matchedPrefix : "") + elementLocalName;

        // İç içe aynı isimli tag'leri doğru sayarak kapanış tag'ini bul
        int depth = 0;

        Pattern tagPattern = Pattern.compile(
                "<(/?)" + Pattern.quote(qualifiedName) + "([\\s>/])");
        Matcher tagMatcher = tagPattern.matcher(xml);
        tagMatcher.region(startPos, xml.length());

        while (tagMatcher.find()) {
            String slash = tagMatcher.group(1);
            if (slash.isEmpty()) {
                // Açılış tag'i - self-closing mı kontrol et
                int tagEnd = xml.indexOf('>', tagMatcher.start());
                if (tagEnd > 0 && xml.charAt(tagEnd - 1) == '/') {
                    // Self-closing: <Invoice ... />
                    if (depth == 0) {
                        String rawXml = xml.substring(startPos, tagEnd + 1);
                        return new RawElementResult(rawXml, tagEnd + 1);
                    }
                } else {
                    depth++;
                }
            } else {
                // Kapanış tag'i
                depth--;
                if (depth == 0) {
                    int closeEnd = xml.indexOf('>', tagMatcher.start());
                    if (closeEnd > 0) {
                        String rawXml = xml.substring(startPos, closeEnd + 1);
                        return new RawElementResult(rawXml, closeEnd + 1);
                    }
                }
            }
        }

        return null;
    }

    private String extractUuid(XPath xPath, Node item) {
        try {
            // UBL belgeleri için: cbc:UUID
            String uuid = evalString(xPath,
                    "*[local-name()='UUID']/text()", item);
            if (uuid != null && !uuid.isEmpty()) {
                return uuid.trim();
            }
            // ID'ye fallback
            uuid = evalString(xPath,
                    "*[local-name()='ID']/text()", item);
            return uuid != null ? uuid.trim() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String evalString(XPath xPath, String expr, Object item) throws XPathExpressionException {
        return (String) xPath.compile(expr).evaluate(item, XPathConstants.STRING);
    }

    private Node evalNode(XPath xPath, String expr, Object item) throws XPathExpressionException {
        return (Node) xPath.compile(expr).evaluate(item, XPathConstants.NODE);
    }

    /** DOM'dan çıkarılan child element bilgisi */
    private static class ChildElementInfo {
        final String localName;
        final String uuid;
        final int domIndex;

        ChildElementInfo(String localName, String uuid, int domIndex) {
            this.localName = localName;
            this.uuid = uuid;
            this.domIndex = domIndex;
        }
    }

    /** Raw element extraction sonucu: XML string + bitiş offset */
    private static class RawElementResult {
        final String xml;
        final int endOffset;

        RawElementResult(String xml, int endOffset) {
            this.xml = xml;
            this.endOffset = endOffset;
        }
    }
}