
import com.itextpdf.kernel.pdf.*;
import com.itextpdf.kernel.pdf.filespec.PdfFileSpec;
import com.itextpdf.kernel.xmp.XMPException;
import com.itextpdf.kernel.xmp.XMPMeta;
import com.itextpdf.kernel.xmp.XMPMetaFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;

public class ZugferdPdfA3Embedder {
    public static void main(String[] args) {
        String sourcePdf = null;
        String dest = null;
        String xmlPath = null;
        boolean showInfo = false;

        // Parse command-line arguments
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-pdf") && i + 1 < args.length) {
                sourcePdf = args[++i];
            } else if (args[i].equals("-xml") && i + 1 < args.length) {
                xmlPath = args[++i];
            } else if (args[i].equals("-o") && i + 1 < args.length) {
                dest = args[++i];
            } else if (args[i].equals("-info")) {
                showInfo = true;
            }
        }

        // Info-Modus: zeigt Informationen über FileSpec Dictionaries an
        if (showInfo) {
            if (sourcePdf == null) {
                System.err.println("Fehler: Parameter -pdf ist erforderlich für -info!");
                System.err.println("Verwendung: java ZugferdPdfA3Embedder -pdf <input.pdf> -info");
                System.exit(1);
            }
            
            try {
                displayFileSpecInfo(sourcePdf);
                System.exit(0);
            } catch (Exception e) {
                System.err.println("Fehler beim Lesen der PDF-Datei: " + e.getMessage());
                e.printStackTrace();
                System.exit(1);
            }
        }

        // Check if all required parameters are provided
        if (sourcePdf == null || dest == null) {
            System.err.println("Fehler: Parameter -pdf und -o sind erforderlich!");
            System.err.println("Verwendung: java ZugferdPdfA3Embedder -pdf <input.pdf> [-xml <invoice.xml>] -o <output.pdf>");
            System.err.println("           java ZugferdPdfA3Embedder -pdf <input.pdf> -info");
            System.exit(1);
        }

        System.out.println("Input PDF: " + sourcePdf);
        if (xmlPath != null) {
            System.out.println("Input XML: " + xmlPath);
        } else {
            System.out.println("Input XML: (keine - nur XMP-Metadaten werden aktualisiert)");
        }
        System.out.println("Output PDF: " + dest);

        try {
            // Vorhandenes PDF/A-3 konformes PDF öffnen
            PdfReader reader = new PdfReader(sourcePdf);
            PdfWriter writer = new PdfWriter(dest);
            PdfDocument pdfDoc = new PdfDocument(reader, writer);

            // XMP-Metadaten für ZUGFeRD/Factur-X hinzufügen
            addZugferdXmpMetadata(pdfDoc);

            // XML-Datei einbetten nach ZUGFeRD/Factur-X Spezifikation (nur wenn angegeben)
            if (xmlPath != null) {
                byte[] xmlData = Files.readAllBytes(Paths.get(xmlPath));
                
                // Embedded File Stream erstellen
                PdfStream embeddedFileStream = new PdfStream(xmlData);
                embeddedFileStream.put(PdfName.Type, PdfName.EmbeddedFile);
                embeddedFileStream.put(PdfName.Subtype, new PdfName("text/xml"));
                
                // Params Dictionary
                PdfDictionary params = new PdfDictionary();
                params.put(PdfName.Size, new PdfNumber(xmlData.length));
                params.put(PdfName.ModDate, new PdfDate().getPdfObject());
                embeddedFileStream.put(PdfName.Params, params);
                embeddedFileStream.makeIndirect(pdfDoc);
                
                // EF Dictionary
                PdfDictionary efDict = new PdfDictionary();
                efDict.put(PdfName.F, embeddedFileStream);
                efDict.put(new PdfName("UF"), embeddedFileStream);
                
                // FileSpec Dictionary
                PdfDictionary fileSpec = new PdfDictionary();
                fileSpec.put(PdfName.Type, PdfName.Filespec);
                fileSpec.put(PdfName.F, new PdfString("factur-x.xml"));
                fileSpec.put(new PdfName("UF"), new PdfString("factur-x.xml"));
                fileSpec.put(PdfName.EF, efDict);
                fileSpec.put(new PdfName("AFRelationship"), new PdfName("Alternative"));  // Alternative statt Data
                fileSpec.put(PdfName.Desc, new PdfString("Factur-X Invoice"));
                fileSpec.makeIndirect(pdfDoc);
                
                // Names Tree registrieren
                PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
                PdfDictionary names = catalog.getAsDictionary(PdfName.Names);
                if (names == null) {
                    names = new PdfDictionary();
                    catalog.put(PdfName.Names, names);
                }
                
                PdfDictionary embeddedFiles = names.getAsDictionary(PdfName.EmbeddedFiles);
                if (embeddedFiles == null) {
                    embeddedFiles = new PdfDictionary();
                    names.put(PdfName.EmbeddedFiles, embeddedFiles);
                }
                
                PdfArray namesArray = new PdfArray();
                namesArray.add(new PdfString("factur-x.xml"));
                namesArray.add(fileSpec);
                embeddedFiles.put(PdfName.Names, namesArray);
                
                // AF Array im Katalog
                PdfArray afArray = new PdfArray();
                afArray.add(fileSpec);
                catalog.put(new PdfName("AF"), afArray);
            }

            pdfDoc.close();
            if (xmlPath != null) {
                System.out.println("PDF/A-3 mit ZUGFeRD XML erstellt: " + dest);
            } else {
                System.out.println("PDF mit XMP-Metadaten aktualisiert: " + dest);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void addZugferdXmpMetadata(PdfDocument pdfDoc) throws Exception {
        // Bestehende XMP-Metadaten lesen oder neu erstellen
        byte[] existingXmp = pdfDoc.getXmpMetadata();
        String baseXmpString;
        
        if (existingXmp != null && existingXmp.length > 0) {
            // XMP existiert bereits - als String einlesen und erweitern
            baseXmpString = new String(existingXmp, "UTF-8");
            
            // Prüfen, ob bereits pdfaid:conformance vorhanden ist, sonst nichts ändern
            // ZUGFeRD Extension Schema vor dem schließenden </rdf:Description> einfügen
            String zugferdExtension = 
                "      <fx:DocumentFileName xmlns:fx='urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#'>factur-x.xml</fx:DocumentFileName>\n" +
                "      <fx:DocumentType xmlns:fx='urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#'>INVOICE</fx:DocumentType>\n" +
                "      <fx:Version xmlns:fx='urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#'>1.0</fx:Version>\n" +
                "      <fx:ConformanceLevel xmlns:fx='urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#'>EN 16931</fx:ConformanceLevel>\n" +
                "      <pdfaExtension:schemas xmlns:pdfaExtension='http://www.aiim.org/pdfa/ns/extension/'\n" +
                "                             xmlns:pdfaSchema='http://www.aiim.org/pdfa/ns/schema#'\n" +
                "                             xmlns:pdfaProperty='http://www.aiim.org/pdfa/ns/property#'>\n" +
                "        <rdf:Bag xmlns:rdf='http://www.w3.org/1999/02/22-rdf-syntax-ns#'>\n" +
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
                "      </pdfaExtension:schemas>\n";
            
            // Vor dem ersten </rdf:Description> einfügen
            int insertPos = baseXmpString.indexOf("</rdf:Description>");
            if (insertPos > 0) {
                baseXmpString = baseXmpString.substring(0, insertPos) + zugferdExtension + baseXmpString.substring(insertPos);
            }
        } else {
            // Keine XMP vorhanden - komplett neu erstellen
            baseXmpString = "<?xpacket begin='\uFEFF' id='W5M0MpCehiHzreSzNTczkc9d'?>\n" +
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
        
        XMPMeta xmp = XMPMetaFactory.parseFromString(baseXmpString);
        pdfDoc.setXmpMetadata(xmp);
    }

    private static String calculateMD5(byte[] data) {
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

    private static void displayFileSpecInfo(String pdfPath) throws IOException {
        PdfReader reader = new PdfReader(pdfPath);
        PdfDocument pdfDoc = new PdfDocument(reader);
        
        System.out.println("=== PDF FileSpec Dictionary Informationen ===");
        System.out.println("PDF: " + pdfPath);
        System.out.println();
        
        // Catalog holen
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        
        // Names Dictionary prüfen
        PdfDictionary names = catalog.getAsDictionary(PdfName.Names);
        if (names == null) {
            System.out.println("Keine Names Dictionary gefunden.");
            pdfDoc.close();
            return;
        }
        
        // EmbeddedFiles Dictionary prüfen
        PdfDictionary embeddedFiles = names.getAsDictionary(PdfName.EmbeddedFiles);
        if (embeddedFiles == null) {
            System.out.println("Keine EmbeddedFiles Dictionary gefunden.");
            pdfDoc.close();
            return;
        }
        
        // Names Array auslesen
        PdfArray namesArray = embeddedFiles.getAsArray(PdfName.Names);
        if (namesArray == null || namesArray.size() == 0) {
            System.out.println("Keine eingebetteten Dateien gefunden.");
            pdfDoc.close();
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
            
            // FileSpec Dictionary Details
            if (fileSpec != null) {
                PdfString f = fileSpec.getAsString(PdfName.F);
                PdfString uf = fileSpec.getAsString(new PdfName("UF"));
                PdfString desc = fileSpec.getAsString(PdfName.Desc);
                PdfName afRel = fileSpec.getAsName(new PdfName("AFRelationship"));
                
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
                        // Stream Details
                        PdfName subtype = embeddedStream.getAsName(PdfName.Subtype);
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
                        
                        // Stream Länge
                        try {
                            byte[] streamData = embeddedStream.getBytes();
                            System.out.println("    Tatsächliche Größe: " + streamData.length + " Bytes");
                            
                            // MD5 Prüfsumme berechnen
                            String md5 = calculateMD5(streamData);
                            System.out.println("    MD5 Checksum: " + md5);
                        } catch (Exception e) {
                            System.out.println("    Fehler beim Lesen der Stream-Daten: " + e.getMessage());
                        }
                    }
                }
            }
            System.out.println();
        }
        
        // AF Array im Catalog prüfen
        PdfArray afArray = catalog.getAsArray(new PdfName("AF"));
        if (afArray != null && afArray.size() > 0) {
            System.out.println("AF Array im Catalog gefunden (" + afArray.size() + " Einträge)");
        }
        
        // XMP Metadaten auslesen
        System.out.println();
        System.out.println("=== XMP Metadaten ===");
        System.out.println();
        
        try {
            byte[] xmpMetadata = pdfDoc.getXmpMetadata();
            if (xmpMetadata != null && xmpMetadata.length > 0) {
                XMPMeta xmp = XMPMetaFactory.parseFromBuffer(xmpMetadata);
                
                // PDF/A Informationen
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
                
                // ZUGFeRD/Factur-X Informationen
                System.out.println("--- ZUGFeRD/Factur-X Informationen ---");
                boolean foundZugferd = false;
                
                try {
                    String xmpString = new String(xmpMetadata, "UTF-8");
                    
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
                        try {
                            String documentFileName = xmp.getPropertyString(detectedNamespace, "DocumentFileName");
                            String documentType = xmp.getPropertyString(detectedNamespace, "DocumentType");
                            String version = xmp.getPropertyString(detectedNamespace, "Version");
                            String conformanceLevel = xmp.getPropertyString(detectedNamespace, "ConformanceLevel");
                            
                            if (documentFileName != null) {
                                System.out.println("DocumentFileName: " + documentFileName);
                                foundZugferd = true;
                            }
                            if (documentType != null) {
                                System.out.println("DocumentType: " + documentType);
                                foundZugferd = true;
                            }
                            if (version != null) {
                                System.out.println("Version: " + version);
                                foundZugferd = true;
                            }
                            if (conformanceLevel != null) {
                                System.out.println("ConformanceLevel: " + conformanceLevel);
                                foundZugferd = true;
                            }
                        } catch (Exception e) {
                            // Wenn XMP API nicht funktioniert, parse manuell
                        }
                        
                        // Falls XMP API nichts findet, parse die XML-Tags manuell
                        if (!foundZugferd) {
                            String[] properties = {"DocumentFileName", "DocumentType", "Version", "ConformanceLevel"};
                            for (String prop : properties) {
                                String openTag = "<" + detectedPrefix + ":" + prop;
                                int propPos = xmpString.indexOf(openTag);
                                if (propPos > 0) {
                                    int valueStart = xmpString.indexOf(">", propPos) + 1;
                                    int valueEnd = xmpString.indexOf("</" + detectedPrefix + ":" + prop + ">", propPos);
                                    if (valueStart > 0 && valueEnd > 0 && valueEnd > valueStart) {
                                        String value = xmpString.substring(valueStart, valueEnd).trim();
                                        System.out.println(prop + ": " + value);
                                        foundZugferd = true;
                                    }
                                }
                            }
                        }
                    }
                    
                    // Extension Schema Informationen prüfen
                    if (xmpString.contains("pdfaExtension:schemas") && (xmpString.contains("ZUGFeRD") || xmpString.contains("factur-x") || xmpString.contains("ferd"))) {
                        System.out.println("\nPDF/A Extension Schema:");
                        
                        if (xmpString.contains("<pdfaSchema:schema>")) {
                            int schemaPos = xmpString.indexOf("<pdfaSchema:schema>");
                            if (schemaPos > 0) {
                                int endPos = xmpString.indexOf("</pdfaSchema:schema>", schemaPos);
                                if (endPos > 0) {
                                    String schemaName = xmpString.substring(schemaPos + 19, endPos);
                                    System.out.println("  Schema: " + schemaName);
                                    foundZugferd = true;
                                }
                            }
                        }
                        if (xmpString.contains("<pdfaSchema:namespaceURI>")) {
                            int nsPos = xmpString.indexOf("<pdfaSchema:namespaceURI>");
                            if (nsPos > 0) {
                                int endPos = xmpString.indexOf("</pdfaSchema:namespaceURI>", nsPos);
                                if (endPos > 0) {
                                    String namespaceUri = xmpString.substring(nsPos + 25, endPos);
                                    System.out.println("  Namespace URI: " + namespaceUri);
                                    foundZugferd = true;
                                }
                            }
                        }
                        if (xmpString.contains("<pdfaSchema:prefix>")) {
                            int prefixPos = xmpString.indexOf("<pdfaSchema:prefix>");
                            if (prefixPos > 0) {
                                int endPos = xmpString.indexOf("</pdfaSchema:prefix>", prefixPos);
                                if (endPos > 0) {
                                    String prefix = xmpString.substring(prefixPos + 19, endPos);
                                    System.out.println("  Prefix: " + prefix);
                                    foundZugferd = true;
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    // Ignorieren
                }
                
                if (!foundZugferd) {
                    System.out.println("Keine ZUGFeRD/Factur-X Metadaten gefunden");
                }
                System.out.println();
                
                // Dublin Core Metadaten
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
                
                // XMP Basic Metadaten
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
                
            } else {
                System.out.println("Keine XMP Metadaten im PDF vorhanden");
            }
        } catch (Exception e) {
            System.out.println("Fehler beim Lesen der XMP Metadaten: " + e.getMessage());
        }
        
        pdfDoc.close();
    }
}
