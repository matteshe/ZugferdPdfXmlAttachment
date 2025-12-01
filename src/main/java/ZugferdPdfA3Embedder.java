
import com.itextpdf.kernel.pdf.*;
import com.itextpdf.kernel.pdf.filespec.PdfFileSpec;
import com.itextpdf.kernel.xmp.XMPException;
import com.itextpdf.kernel.xmp.XMPMeta;
import com.itextpdf.kernel.xmp.XMPMetaFactory;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;

public class ZugferdPdfA3Embedder {
    public static void main(String[] args) {
        // Setze Konsolen-Ausgabe auf UTF-8 für korrekte Darstellung von Umlauten
        try {
            System.setOut(new PrintStream(System.out, true, "UTF-8"));
            System.setErr(new PrintStream(System.err, true, "UTF-8"));
        } catch (UnsupportedEncodingException e) {
            // Fallback auf Standard-Encoding
        }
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

        // Info-Modus: zeigt Informationen ueber FileSpec Dictionaries an
        if (showInfo) {
            if (sourcePdf == null) {
                System.err.println("Fehler: Parameter -pdf ist erforderlich fuer -info!");
                System.err.println("Verwendung: java ZugferdPdfA3Embedder -pdf <input.pdf> -info");
                System.exit(1);
            }
            
            try {
                PdfReader reader = new PdfReader(sourcePdf);
                PdfDocument pdfDoc = new PdfDocument(reader);
                
                System.out.println("=== PDF Analyse ===");
                System.out.println("PDF: " + sourcePdf);
                System.out.println();
                
                displayEmbeddedFiles(pdfDoc);
                displayXmpMetadata(pdfDoc);
                
                pdfDoc.close();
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
            } else {
                // Kein XML angegeben - ändere Dateinamen im FileSpec auf factur-x.xml
                PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
                PdfDictionary names = catalog.getAsDictionary(PdfName.Names);
                
                if (names != null) {
                    PdfDictionary embeddedFiles = names.getAsDictionary(PdfName.EmbeddedFiles);
                    if (embeddedFiles != null) {
                        PdfArray namesArray = embeddedFiles.getAsArray(PdfName.Names);
                        if (namesArray != null && namesArray.size() >= 2) {
                            // Prüfe den Namen im Names Array
                            PdfString firstName = namesArray.getAsString(0);
                            if (firstName != null && !firstName.getValue().equals("factur-x.xml")) {
                                // Hole den FileSpec
                                PdfDictionary fileSpec = namesArray.getAsDictionary(1);
                                
                                // Ändere den Namen im Names Array
                                namesArray.set(0, new PdfString("factur-x.xml"));
                                
                                // Ändere auch F und UF im FileSpec Dictionary
                                if (fileSpec != null) {
                                    fileSpec.put(PdfName.F, new PdfString("factur-x.xml"));
                                    fileSpec.put(new PdfName("UF"), new PdfString("factur-x.xml"));
                                }
                            }
                        }
                    }
                }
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
            
            // Prüfen, ob bereits ZUGFeRD Metadaten vorhanden sind
            if (baseXmpString.contains("pdfaExtension:schemas") && 
                (baseXmpString.contains("ZUGFeRD") || baseXmpString.contains("factur-x") || baseXmpString.contains("ferd"))) {
                // ZUGFeRD Metadaten existieren bereits - nichts ändern
                return;
            }
            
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

    private static void displayEmbeddedFiles(PdfDocument pdfDoc) {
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

    private static void displayFileSpecDetails(PdfDictionary fileSpec) {
        if (fileSpec == null) return;
        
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
                displayEmbeddedStreamDetails(embeddedStream);
            }
        }
    }

    private static void displayEmbeddedStreamDetails(PdfStream embeddedStream) {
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

    private static void displayXmpMetadata(PdfDocument pdfDoc) {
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

    private static void displayPdfAInfo(XMPMeta xmp) {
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

    private static void displayZugferdInfo(XMPMeta xmp, String xmpString) {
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

    private static boolean displayZugferdProperties(XMPMeta xmp, String namespace, String prefix, String xmpString) {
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

    private static boolean displayZugferdExtensionSchema(String xmpString) {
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
                String prefix = xmpString.substring(valueStart, valueEnd).trim();
                if (!prefix.isEmpty() && prefix.length() <= 5) {
                    System.out.println("  Prefix: " + prefix);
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
                    String prefix = xmpString.substring(valueStart, valueEnd).trim();
                    if (!prefix.isEmpty() && prefix.length() <= 5) {
                        System.out.println("  Prefix: " + prefix);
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
                    String prefix = xmpString.substring(valueStart, valueEnd).trim();
                    if (!prefix.isEmpty() && prefix.length() <= 5) {
                        System.out.println("  Prefix: " + prefix);
                        found = true;
                    }
                }
            }
        }
        
        return found;
    }

    private static void displayDublinCoreInfo(XMPMeta xmp) {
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

    private static void displayXmpBasicInfo(XMPMeta xmp) {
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
}
