package io.mersel.dss.verify.api.xml;

import javax.xml.namespace.NamespaceContext;
import java.util.Iterator;

/**
 * StandardBusinessDocument (SBD) zarflarında kullanılan namespace prefix'lerini
 * XPath değerlendirmesi için çözen {@link NamespaceContext} uyarlaması.
 *
 * <p>Desteklenen prefix'ler:</p>
 * <ul>
 *   <li>{@code sh}  - StandardBusinessDocumentHeader</li>
 *   <li>{@code ef}  - GİB Package namespace</li>
 *   <li>{@code cbc} - UBL CommonBasicComponents</li>
 *   <li>{@code cac} - UBL CommonAggregateComponents</li>
 * </ul>
 *
 * <p>Yalnızca {@link #getNamespaceURI(String)} çağrıları için anlamlı sonuç
 * üretilir; ters yönlü çağrılar XPath kullanımında gerekmediğinden
 * desteklenmez.</p>
 */
public class SbdNamespaceContext implements NamespaceContext {

    @Override
    public String getNamespaceURI(String prefix) {
        if ("sh".equals(prefix)) {
            return "http://www.unece.org/cefact/namespaces/StandardBusinessDocumentHeader";
        } else if ("ef".equals(prefix)) {
            return "http://www.efatura.gov.tr/package-namespace";
        } else if ("cbc".equals(prefix)) {
            return "urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2";
        } else if ("cac".equals(prefix)) {
            return "urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2";
        }
        return null;
    }

    @Override
    public String getPrefix(String namespaceURI) {
        return null;
    }

    @Override
    public Iterator getPrefixes(String namespaceURI) {
        return null;
    }
}

