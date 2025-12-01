import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.xmp.XMPMeta;
import com.itextpdf.kernel.xmp.XMPMetaFactory;

/**
 * Verwaltet XMP-Metadaten für ZUGFeRD/Factur-X PDF-Dokumente.
 */
public class XmpMetadataManager {
    
    /**
     * Erstellt und setzt neue ZUGFeRD-konforme XMP-Metadaten.
     * Vorhandene XMP-Metadaten werden komplett ersetzt.
     * 
     * @param pdfDoc Das PDF-Dokument
     * @throws Exception bei Fehlern
     */
    public void createZugferdXmpMetadata(PdfDocument pdfDoc) throws Exception {
        // XMP-Metadaten komplett neu erstellen
        String xmpString = buildZugferdXmpString();
        XMPMeta xmp = XMPMetaFactory.parseFromString(xmpString);
        pdfDoc.setXmpMetadata(xmp);
    }
    
    /**
     * Baut den kompletten XMP-String mit ZUGFeRD-Metadaten auf.
     * 
     * @return XMP-String
     */
    private String buildZugferdXmpString() {
        return "<?xpacket begin='\uFEFF' id='W5M0MpCehiHzreSzNTczkc9d'?>\n" +
            "<x:xmpmeta xmlns:x='adobe:ns:meta/'>\n" +
            "  <rdf:RDF xmlns:rdf='http://www.w3.org/1999/02/22-rdf-syntax-ns#'>\n" +
            "    <rdf:Description rdf:about=''\n" +
            "        xmlns:pdfaid='http://www.aiim.org/pdfa/ns/id/'\n" +
            "        xmlns:fx='urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#'\n" +
            "        xmlns:pdfaExtension='http://www.aiim.org/pdfa/ns/extension/'\n" +
            "        xmlns:pdfaSchema='http://www.aiim.org/pdfa/ns/schema#'\n" +
            "        xmlns:pdfaProperty='http://www.aiim.org/pdfa/ns/property#'>\n" +
            "      <pdfaid:part>3</pdfaid:part>\n" +
            "      <pdfaid:conformance>A</pdfaid:conformance>\n" +
            "      <fx:DocumentFileName>factur-x.xml</fx:DocumentFileName>\n" +
            "      <fx:DocumentType>INVOICE</fx:DocumentType>\n" +
            "      <fx:Version>1.0</fx:Version>\n" +
            "      <fx:ConformanceLevel>EN 16931</fx:ConformanceLevel>\n" +
            "      <pdfaExtension:schemas>\n" +
            "        <rdf:Bag>\n" +
            "          <rdf:li rdf:parseType='Resource'>\n" +
            "            <pdfaSchema:schema>ZUGFeRD PDFA Extension Schema</pdfaSchema:schema>\n" +
            "            <pdfaSchema:namespaceURI>urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#</pdfaSchema:namespaceURI>\n" +
            "            <pdfaSchema:prefix>fx</pdfaSchema:prefix>\n" +
            "            <pdfaSchema:property>\n" +
            "              <rdf:Seq>\n" +
            "                <rdf:li rdf:parseType='Resource'>\n" +
            "                  <pdfaProperty:name>DocumentFileName</pdfaProperty:name>\n" +
            "                  <pdfaProperty:valueType>Text</pdfaProperty:valueType>\n" +
            "                  <pdfaProperty:category>external</pdfaProperty:category>\n" +
            "                  <pdfaProperty:description>name of the embedded xml invoice file</pdfaProperty:description>\n" +
            "                </rdf:li>\n" +
            "                <rdf:li rdf:parseType='Resource'>\n" +
            "                  <pdfaProperty:name>DocumentType</pdfaProperty:name>\n" +
            "                  <pdfaProperty:valueType>Text</pdfaProperty:valueType>\n" +
            "                  <pdfaProperty:category>external</pdfaProperty:category>\n" +
            "                  <pdfaProperty:description>INVOICE</pdfaProperty:description>\n" +
            "                </rdf:li>\n" +
            "                <rdf:li rdf:parseType='Resource'>\n" +
            "                  <pdfaProperty:name>Version</pdfaProperty:name>\n" +
            "                  <pdfaProperty:valueType>Text</pdfaProperty:valueType>\n" +
            "                  <pdfaProperty:category>external</pdfaProperty:category>\n" +
            "                  <pdfaProperty:description>The actual version of the ZUGFeRD XML schema</pdfaProperty:description>\n" +
            "                </rdf:li>\n" +
            "                <rdf:li rdf:parseType='Resource'>\n" +
            "                  <pdfaProperty:name>ConformanceLevel</pdfaProperty:name>\n" +
            "                  <pdfaProperty:valueType>Text</pdfaProperty:valueType>\n" +
            "                  <pdfaProperty:category>external</pdfaProperty:category>\n" +
            "                  <pdfaProperty:description>The conformance level of the ZUGFeRD XML instance</pdfaProperty:description>\n" +
            "                </rdf:li>\n" +
            "              </rdf:Seq>\n" +
            "            </pdfaSchema:property>\n" +
            "          </rdf:li>\n" +
            "        </rdf:Bag>\n" +
            "      </pdfaExtension:schemas>\n" +
            "    </rdf:Description>\n" +
            "  </rdf:RDF>\n" +
            "</x:xmpmeta>\n" +
            "<?xpacket end='w'?>";
    }
}
