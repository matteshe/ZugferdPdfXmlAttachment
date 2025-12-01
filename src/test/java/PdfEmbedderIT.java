import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.itextpdf.kernel.pdf.*;

import java.nio.file.Path;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration Tests mit echten PDF-Objekten.
 * Diese Tests verwenden das Dateisystem und echte iText-Objekte.
 * Werden nur beim Pre-Commit Hook ausgeführt (mvn verify).
 */
public class PdfEmbedderIT {
    
    @Test
    void testEmbedXmlIntegration(@TempDir Path tempDir) throws Exception {
        // Erstelle Test-PDF
        Path pdfPath = tempDir.resolve("test.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toString());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        pdfDoc.close();
        
        // Erstelle Test-XML
        Path xmlPath = tempDir.resolve("invoice.xml");
        String xmlContent = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<Invoice></Invoice>";
        Files.write(xmlPath, xmlContent.getBytes("UTF-8"));
        
        // Embed XML
        Path outputPath = tempDir.resolve("output.pdf");
        PdfReader reader = new PdfReader(pdfPath.toString());
        PdfWriter outWriter = new PdfWriter(outputPath.toString());
        PdfDocument resultDoc = new PdfDocument(reader, outWriter);
        
        PdfEmbedder embedder = new PdfEmbedder();
        embedder.embedXml(resultDoc, xmlPath.toString());
        
        resultDoc.close();
        
        // Verifiziere Ergebnis
        assertTrue(Files.exists(outputPath), "Output PDF sollte existieren");
        
        PdfReader resultReader = new PdfReader(outputPath.toString());
        PdfDocument verifyDoc = new PdfDocument(resultReader);
        
        PdfDictionary catalog = verifyDoc.getCatalog().getPdfObject();
        PdfDictionary names = catalog.getAsDictionary(PdfName.Names);
        assertNotNull(names, "Names Dictionary sollte existieren");
        
        PdfDictionary embeddedFiles = names.getAsDictionary(PdfName.EmbeddedFiles);
        assertNotNull(embeddedFiles, "EmbeddedFiles Dictionary sollte existieren");
        
        PdfArray namesArray = embeddedFiles.getAsArray(PdfName.Names);
        assertNotNull(namesArray, "Names Array sollte existieren");
        assertTrue(namesArray.size() >= 2, "Names Array sollte Datei enthalten");
        
        PdfString fileName = namesArray.getAsString(0);
        assertEquals("factur-x.xml", fileName.getValue(), "Dateiname sollte factur-x.xml sein");
        
        PdfDictionary fileSpec = namesArray.getAsDictionary(1);
        assertNotNull(fileSpec, "FileSpec sollte existieren");
        
        PdfName afRel = fileSpec.getAsName(new PdfName("AFRelationship"));
        assertEquals("Data", afRel.getValue(), "AFRelationship sollte Data sein");
        
        verifyDoc.close();
    }
    
    @Test
    void testUpdateMetadataOnlyIntegration(@TempDir Path tempDir) throws Exception {
        // PDF mit existierendem Embedded File
        Path pdfPath = tempDir.resolve("existing.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toString());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Embedded File mit falschem Namen
        byte[] testData = "<?xml version=\"1.0\"?>".getBytes();
        PdfStream embeddedStream = new PdfStream(testData);
        embeddedStream.put(PdfName.Subtype, new PdfName("application/xml"));
        embeddedStream.makeIndirect(pdfDoc);
        
        PdfDictionary efDict = new PdfDictionary();
        efDict.put(PdfName.F, embeddedStream);
        
        PdfDictionary fileSpec = new PdfDictionary();
        fileSpec.put(PdfName.Type, PdfName.Filespec);
        fileSpec.put(PdfName.F, new PdfString("wrong-name.xml"));
        fileSpec.put(PdfName.EF, efDict);
        fileSpec.put(new PdfName("AFRelationship"), new PdfName("Alternative"));
        fileSpec.makeIndirect(pdfDoc);
        
        PdfArray namesArray = new PdfArray();
        namesArray.add(new PdfString("wrong-name.xml"));
        namesArray.add(fileSpec);
        
        PdfDictionary embeddedFiles = new PdfDictionary();
        embeddedFiles.put(PdfName.Names, namesArray);
        
        PdfDictionary names = new PdfDictionary();
        names.put(PdfName.EmbeddedFiles, embeddedFiles);
        
        pdfDoc.getCatalog().getPdfObject().put(PdfName.Names, names);
        pdfDoc.close();
        
        // Update Metadata
        Path outputPath = tempDir.resolve("updated.pdf");
        PdfReader reader = new PdfReader(pdfPath.toString());
        PdfWriter outWriter = new PdfWriter(outputPath.toString());
        PdfDocument resultDoc = new PdfDocument(reader, outWriter);
        
        PdfEmbedder embedder = new PdfEmbedder();
        embedder.updateMetadataOnly(resultDoc);
        
        resultDoc.close();
        
        // Verifiziere Korrekturen
        PdfReader resultReader = new PdfReader(outputPath.toString());
        PdfDocument verifyDoc = new PdfDocument(resultReader);
        
        PdfDictionary resultNames = verifyDoc.getCatalog().getPdfObject()
            .getAsDictionary(PdfName.Names);
        PdfDictionary resultEmbedded = resultNames.getAsDictionary(PdfName.EmbeddedFiles);
        PdfArray resultArray = resultEmbedded.getAsArray(PdfName.Names);
        
        PdfString resultFileName = resultArray.getAsString(0);
        assertEquals("factur-x.xml", resultFileName.getValue(), 
                    "Dateiname sollte korrigiert sein");
        
        PdfDictionary resultFileSpec = resultArray.getAsDictionary(1);
        PdfName resultAfRel = resultFileSpec.getAsName(new PdfName("AFRelationship"));
        assertEquals("Data", resultAfRel.getValue(), 
                    "AFRelationship sollte auf Data korrigiert sein");
        
        PdfDictionary resultEf = resultFileSpec.getAsDictionary(PdfName.EF);
        PdfStream resultStream = resultEf.getAsStream(PdfName.F);
        PdfName resultSubtype = resultStream.getAsName(PdfName.Subtype);
        assertEquals("text/xml", resultSubtype.getValue(), 
                    "Subtype sollte auf text/xml korrigiert sein");
        
        verifyDoc.close();
    }
    
    @Test
    void testFullWorkflowIntegration(@TempDir Path tempDir) throws Exception {
        // Kompletter Workflow: PDF erstellen -> XML einbetten -> Info anzeigen
        Path pdfPath = tempDir.resolve("original.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toString());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        pdfDoc.close();
        
        Path xmlPath = tempDir.resolve("invoice.xml");
        String xmlContent = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                           "<rsm:CrossIndustryInvoice></rsm:CrossIndustryInvoice>";
        Files.write(xmlPath, xmlContent.getBytes("UTF-8"));
        
        // Embed
        Path embeddedPath = tempDir.resolve("embedded.pdf");
        PdfReader reader1 = new PdfReader(pdfPath.toString());
        PdfWriter writer1 = new PdfWriter(embeddedPath.toString());
        PdfDocument doc1 = new PdfDocument(reader1, writer1);
        
        PdfEmbedder embedder = new PdfEmbedder();
        embedder.embedXml(doc1, xmlPath.toString());
        doc1.close();
        
        // Info Display
        PdfReader reader2 = new PdfReader(embeddedPath.toString());
        PdfDocument doc2 = new PdfDocument(reader2);
        
        PdfInfoDisplay display = new PdfInfoDisplay();
        // Info wird auf System.out ausgegeben, hier nur testen dass kein Fehler auftritt
        assertDoesNotThrow(() -> display.displayAllInfo(doc2, embeddedPath.toString()));
        
        doc2.close();
        
        assertTrue(Files.exists(embeddedPath), "Embedded PDF sollte existieren");
    }
}
