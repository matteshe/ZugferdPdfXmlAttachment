import com.itextpdf.kernel.pdf.*;
import com.itextpdf.kernel.xmp.XMPMeta;
import com.itextpdf.kernel.xmp.XMPMetaFactory;
import java.security.MessageDigest;

/**
 * Zeigt Informationen über eingebettete Dateien und XMP-Metadaten an.
 */
public class PdfInfoDisplay {
    
    /**
     * Zeigt alle Informationen über ein PDF an.
     * 
     * @param pdfDoc Das PDF-Dokument
     * @param sourcePdf Pfad zur PDF-Datei
     */
    public void displayAllInfo(PdfDocument pdfDoc, String sourcePdf) {
        System.out.println("=== PDF Analyse ===");
        System.out.println("PDF: " + sourcePdf);
        System.out.println();
        
        displayEmbeddedFiles(pdfDoc);
        displayXmpMetadata(pdfDoc);
    }
    
    /**
     * Zeigt Informationen über eingebettete Dateien an.
     */
    private void displayEmbeddedFiles(PdfDocument pdfDoc) {
        System.out.println("=== Eingebettete Dateien ===");
        System.out.println();
        
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        
        // Names Dictionary prüfen
        PdfDictionary names = catalog.getAsDictionary(PdfName.Names);
        if (names == null) {
            System.out.println("Keine Names Dictionary gefunden.");
            return;
        }
        
        // EmbeddedFiles Dictionary prüfen
        PdfDictionary embeddedFiles = names.getAsDictionary(PdfName.EmbeddedFiles);
        if (embeddedFiles == null) {
            System.out.println("Keine EmbeddedFiles Dictionary gefunden.");
            return;
        }
        
        // Names Array auslesen
        PdfArray namesArray = embeddedFiles.getAsArray(PdfName.Names);
        if (namesArray == null || namesArray.size() == 0) {
            System.out.println("Keine eingebetteten Dateien gefunden.");
            return;
        }
        
        System.out.println("Anzahl eingebetteter Dateien: " + (namesArray.size() / 2));
        System.out.println();
        
        // Durch alle FileSpecs iterieren (Namen und FileSpec Paare)
        for (int i = 0; i < namesArray.size(); i += 2) {
            String fileName = namesArray.getAsString(i).getValue();
            PdfDictionary fileSpec = namesArray.getAsDictionary(i + 1);
            
            System.out.println("--- Eingebettete Datei " + ((i / 2) + 1) + " ---");
            System.out.println("Dateiname: " + fileName);
            
            displayFileSpecDetails(fileSpec);
            System.out.println();
        }
        
        // AF Array im Catalog prüfen
        PdfArray afArray = catalog.getAsArray(new PdfName("AF"));
        if (afArray != null && afArray.size() > 0) {
            System.out.println("AF Array im Catalog gefunden (" + afArray.size() + " Eintraege)");
        }
        System.out.println();
    }
    
    /**
     * Zeigt Details eines FileSpec Dictionary an.
     */
    private void displayFileSpecDetails(PdfDictionary fileSpec) {
        if (fileSpec == null) return;
        
        PdfName type = fileSpec.getAsName(PdfName.Type);
        PdfString f = fileSpec.getAsString(PdfName.F);
        PdfString uf = fileSpec.getAsString(new PdfName("UF"));
        PdfString desc = fileSpec.getAsString(PdfName.Desc);
        PdfName afRel = fileSpec.getAsName(new PdfName("AFRelationship"));
        
        if (type != null) System.out.println("Type: " + type.getValue());
        if (f != null) System.out.println("F (Filename): " + f.getValue());
        if (uf != null) System.out.println("UF (Unicode Filename): " + uf.getValue());
        if (desc != null) System.out.println("Desc (Description): " + desc.getValue());
        if (afRel != null) System.out.println("AFRelationship: " + afRel.getValue());
        
        // EF Dictionary (Embedded File Stream)
        PdfDictionary ef = fileSpec.getAsDictionary(PdfName.EF);
        if (ef != null) {
            System.out.println();
            System.out.println("  EF Dictionary:");
            PdfStream embeddedStream = ef.getAsStream(PdfName.F);
            if (embeddedStream != null) {
                displayEmbeddedStreamDetails(embeddedStream);
            }
        }
    }
    
    /**
     * Zeigt Details eines Embedded File Stream an.
     */
    private void displayEmbeddedStreamDetails(PdfStream embeddedStream) {
        // Stream Details
        PdfName type = embeddedStream.getAsName(PdfName.Type);
        PdfName subtype = embeddedStream.getAsName(PdfName.Subtype);
        
        if (type != null) {
            System.out.println("    Type: " + type.getValue());
        } else {
            // Prüfe ob Type vorhanden ist aber nicht als Name gespeichert
            PdfObject typeObj = embeddedStream.get(PdfName.Type);
            if (typeObj != null) {
                System.out.println("    Type: " + typeObj.toString());
            } else {
                // Type ist optional bei Streams, wird oft weggelassen
                System.out.println("    Type: (nicht gesetzt - implizit EmbeddedFile)");
            }
        }
        if (subtype != null) {
            System.out.println("    Subtype: " + subtype.getValue());
        }
        
        // Params Dictionary
        PdfDictionary params = embeddedStream.getAsDictionary(PdfName.Params);
        if (params != null) {
            System.out.println("    Params:");
            PdfNumber size = params.getAsNumber(PdfName.Size);
            PdfString modDate = params.getAsString(PdfName.ModDate);
            PdfString checksum = params.getAsString(new PdfName("CheckSum"));
            
            if (size != null) System.out.println("      Size: " + size.longValue() + " Bytes");
            if (modDate != null) System.out.println("      ModDate: " + modDate.getValue());
            if (checksum != null) System.out.println("      CheckSum: " + checksum.getValue());
        }
        
        // Stream Laenge
        try {
            byte[] streamData = embeddedStream.getBytes();
            System.out.println("    Tatsaechliche Groesse: " + streamData.length + " Bytes");
            
            // MD5 Prüfsumme berechnen
            String md5 = calculateMD5(streamData);
            System.out.println("    MD5 Checksum: " + md5);
        } catch (Exception e) {
            System.out.println("    Fehler beim Lesen der Stream-Daten: " + e.getMessage());
        }
    }
    
    /**
     * Zeigt XMP-Metadaten an.
     */
    private void displayXmpMetadata(PdfDocument pdfDoc) {
        System.out.println("=== XMP Metadaten ===");
        System.out.println();
        
        try {
            byte[] xmpMetadata = pdfDoc.getXmpMetadata();
            if (xmpMetadata != null && xmpMetadata.length > 0) {
                XMPMeta xmp = XMPMetaFactory.parseFromBuffer(xmpMetadata);
                String xmpString = new String(xmpMetadata, "UTF-8");
                
                displayPdfAInfo(xmp);
                displayZugferdInfo(xmp, xmpString);
                displayDublinCoreInfo(xmp);
                displayXmpBasicInfo(xmp);
                
            } else {
                System.out.println("Keine XMP Metadaten im PDF vorhanden");
            }
        } catch (Exception e) {
            System.out.println("Fehler beim Lesen der XMP Metadaten: " + e.getMessage());
        }
    }
    
    /**
     * Zeigt PDF/A Informationen an.
     */
    private void displayPdfAInfo(XMPMeta xmp) {
        System.out.println("--- PDF/A Informationen ---");
        try {
            String pdfaPart = xmp.getPropertyString("http://www.aiim.org/pdfa/ns/id/", "part");
            String pdfaConformance = xmp.getPropertyString("http://www.aiim.org/pdfa/ns/id/", "conformance");
            if (pdfaPart != null) System.out.println("PDF/A Part: " + pdfaPart);
            if (pdfaConformance != null) System.out.println("PDF/A Conformance: " + pdfaConformance);
        } catch (Exception e) {
            System.out.println("Keine PDF/A Metadaten gefunden");
        }
        System.out.println();
    }
    
    /**
     * Zeigt ZUGFeRD/Factur-X Informationen an.
     */
    private void displayZugferdInfo(XMPMeta xmp, String xmpString) {
        System.out.println("--- ZUGFeRD/Factur-X Informationen ---");
        boolean foundZugferd = false;
        
        try {
            // Suche nach verschiedenen ZUGFeRD/Factur-X Namespaces
            String[] zugferdNamespaces = {
                "urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#",
                "urn:ferd:pdfa:CrossIndustryDocument:invoice:1p0#",
                "urn:zugferd:pdfa:CrossIndustryDocument:invoice:1p0#"
            };
            
            String detectedPrefix = null;
            String detectedNamespace = null;
            
            // Erkenne den verwendeten Namespace und Prefix
            for (String ns : zugferdNamespaces) {
                if (xmpString.contains(ns)) {
                    detectedNamespace = ns;
                    // Versuche den Prefix zu finden
                    if (xmpString.contains("xmlns:fx='" + ns + "'") || xmpString.contains("xmlns:fx=\"" + ns + "\"")) {
                        detectedPrefix = "fx";
                    } else if (xmpString.contains("xmlns:zf='" + ns + "'") || xmpString.contains("xmlns:zf=\"" + ns + "\"")) {
                        detectedPrefix = "zf";
                    }
                    break;
                }
            }
            
            if (detectedNamespace != null && detectedPrefix != null) {
                // Versuche Properties über XMP API zu lesen
                foundZugferd = displayZugferdProperties(xmp, detectedNamespace, detectedPrefix, xmpString);
            }
            
            // Extension Schema Informationen prüfen
            if (xmpString.contains("pdfaExtension:schemas") && (xmpString.contains("ZUGFeRD") || xmpString.contains("factur-x") || xmpString.contains("ferd"))) {
                foundZugferd = displayZugferdExtensionSchema(xmpString) || foundZugferd;
            }
        } catch (Exception e) {
            // Ignorieren
        }
        
        if (!foundZugferd) {
            System.out.println("Keine ZUGFeRD/Factur-X Metadaten gefunden");
        }
        System.out.println();
    }
    
    /**
     * Zeigt ZUGFeRD Properties an.
     */
    private boolean displayZugferdProperties(XMPMeta xmp, String namespace, String prefix, String xmpString) {
        boolean found = false;
        
        try {
            String documentFileName = xmp.getPropertyString(namespace, "DocumentFileName");
            String documentType = xmp.getPropertyString(namespace, "DocumentType");
            String version = xmp.getPropertyString(namespace, "Version");
            String conformanceLevel = xmp.getPropertyString(namespace, "ConformanceLevel");
            
            if (documentFileName != null) {
                System.out.println("DocumentFileName: " + documentFileName);
                found = true;
            }
            if (documentType != null) {
                System.out.println("DocumentType: " + documentType);
                found = true;
            }
            if (version != null) {
                System.out.println("Version: " + version);
                found = true;
            }
            if (conformanceLevel != null) {
                System.out.println("ConformanceLevel: " + conformanceLevel);
                found = true;
            }
        } catch (Exception e) {
            // Wenn XMP API nicht funktioniert, parse manuell
        }
        
        // Falls XMP API nichts findet, parse die XML-Tags manuell
        if (!found) {
            String[] properties = {"DocumentFileName", "DocumentType", "Version", "ConformanceLevel"};
            for (String prop : properties) {
                String openTag = "<" + prefix + ":" + prop;
                int propPos = xmpString.indexOf(openTag);
                if (propPos > 0) {
                    int valueStart = xmpString.indexOf(">", propPos) + 1;
                    int valueEnd = xmpString.indexOf("</" + prefix + ":" + prop + ">", propPos);
                    if (valueStart > 0 && valueEnd > 0 && valueEnd > valueStart) {
                        String value = xmpString.substring(valueStart, valueEnd).trim();
                        System.out.println(prop + ": " + value);
                        found = true;
                    }
                }
            }
        }
        
        return found;
    }
    
    /**
     * Zeigt ZUGFeRD Extension Schema an.
     */
    private boolean displayZugferdExtensionSchema(String xmpString) {
        boolean found = false;
        System.out.println("\nPDF/A Extension Schema:");
        
        // Suche nach Schema Name
        if (xmpString.contains("ZUGFeRD PDFA Extension Schema")) {
            System.out.println("  Schema: ZUGFeRD PDFA Extension Schema");
            found = true;
        }
        
        // Suche nach Namespace URI - flexibel
        String[] possibleNamespaces = {
            "urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#",
            "urn:ferd:pdfa:CrossIndustryDocument:invoice:1p0#",
            "urn:zugferd:pdfa:CrossIndustryDocument:invoice:1p0#"
        };
        for (String ns : possibleNamespaces) {
            if (xmpString.contains(ns)) {
                System.out.println("  Namespace URI: " + ns);
                found = true;
                break;
            }
        }
        
        // Suche nach Prefix - Variante 1: Als Tag <pdfaSchema:prefix>fx</pdfaSchema:prefix>
        int prefixTagStart = xmpString.indexOf("Schema:prefix>");
        boolean foundPrefixTag = false;
        if (prefixTagStart > 0) {
            int valueStart = prefixTagStart + 14; // nach "Schema:prefix>"
            int valueEnd = xmpString.indexOf("<", valueStart);
            if (valueEnd > valueStart && (valueEnd - valueStart) < 10) {
                String prefixValue = xmpString.substring(valueStart, valueEnd).trim();
                if (!prefixValue.isEmpty() && prefixValue.length() <= 5) {
                    System.out.println("  Prefix: " + prefixValue);
                    found = true;
                    foundPrefixTag = true;
                }
            }
        }
        
        // Variante 2: Als Attribut pdfaSchema:prefix="zf" (nur wenn Tag nicht gefunden)
        if (!foundPrefixTag) {
            int prefixAttr = xmpString.indexOf(":prefix=\"");
            if (prefixAttr > 0) {
                int valueStart = prefixAttr + 9; // nach ':prefix="'
                int valueEnd = xmpString.indexOf("\"", valueStart);
                if (valueEnd > valueStart && (valueEnd - valueStart) < 10) {
                    String prefixValue = xmpString.substring(valueStart, valueEnd).trim();
                    if (!prefixValue.isEmpty() && prefixValue.length() <= 5) {
                        System.out.println("  Prefix: " + prefixValue);
                        found = true;
                        foundPrefixTag = true;
                    }
                }
            }
        }
        
        // Variante 3: Mit einfachen Anführungszeichen (nur wenn noch nicht gefunden)
        if (!foundPrefixTag) {
            int prefixAttr = xmpString.indexOf(":prefix='");
            if (prefixAttr > 0) {
                int valueStart = prefixAttr + 9; // nach ":prefix='"
                int valueEnd = xmpString.indexOf("'", valueStart);
                if (valueEnd > valueStart && (valueEnd - valueStart) < 10) {
                    String prefixValue = xmpString.substring(valueStart, valueEnd).trim();
                    if (!prefixValue.isEmpty() && prefixValue.length() <= 5) {
                        System.out.println("  Prefix: " + prefixValue);
                        found = true;
                    }
                }
            }
        }
        
        return found;
    }
    
    /**
     * Zeigt Dublin Core Metadaten an.
     */
    private void displayDublinCoreInfo(XMPMeta xmp) {
        System.out.println("--- Dublin Core Metadaten ---");
        try {
            String title = xmp.getPropertyString("http://purl.org/dc/elements/1.1/", "title");
            String creator = xmp.getPropertyString("http://purl.org/dc/elements/1.1/", "creator");
            String subject = xmp.getPropertyString("http://purl.org/dc/elements/1.1/", "subject");
            
            if (title != null) System.out.println("Title: " + title);
            if (creator != null) System.out.println("Creator: " + creator);
            if (subject != null) System.out.println("Subject: " + subject);
            
            if (title == null && creator == null && subject == null) {
                System.out.println("Keine Dublin Core Metadaten gefunden");
            }
        } catch (Exception e) {
            System.out.println("Keine Dublin Core Metadaten gefunden");
        }
        System.out.println();
    }
    
    /**
     * Zeigt XMP Basic Metadaten an.
     */
    private void displayXmpBasicInfo(XMPMeta xmp) {
        System.out.println("--- XMP Basic Metadaten ---");
        try {
            String createDate = xmp.getPropertyString("http://ns.adobe.com/xap/1.0/", "CreateDate");
            String modifyDate = xmp.getPropertyString("http://ns.adobe.com/xap/1.0/", "ModifyDate");
            String creatorTool = xmp.getPropertyString("http://ns.adobe.com/xap/1.0/", "CreatorTool");
            
            if (createDate != null) System.out.println("CreateDate: " + createDate);
            if (modifyDate != null) System.out.println("ModifyDate: " + modifyDate);
            if (creatorTool != null) System.out.println("CreatorTool: " + creatorTool);
            
            if (createDate == null && modifyDate == null && creatorTool == null) {
                System.out.println("Keine XMP Basic Metadaten gefunden");
            }
        } catch (Exception e) {
            System.out.println("Keine XMP Basic Metadaten gefunden");
        }
    }
    
    /**
     * Berechnet MD5-Hash für Daten.
     */
    private String calculateMD5(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
