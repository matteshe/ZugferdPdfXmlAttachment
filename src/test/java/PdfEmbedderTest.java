import com.itextpdf.kernel.pdf.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit Tests für PdfEmbedder.
 * Diese Tests nutzen echte PDF-Objekte für präzise Tests der Geschäftslogik.
 * Für umfassende Integration Tests mit Dateisystem siehe PdfEmbedderIT.java
 */
class PdfEmbedderTest {
    
    private PdfEmbedder embedder;
    
    @BeforeEach
    void setUp() {
        embedder = new PdfEmbedder();
    }
    
    @Test
    void testEmbedXml(@TempDir Path tempDir) throws Exception {
        // Erstelle Test-PDF
        Path pdfPath = tempDir.resolve("input.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        pdfDoc.close();
        
        // Erstelle Test-XML
        Path xmlPath = tempDir.resolve("invoice.xml");
        String xmlContent = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Invoice></Invoice>";
        Files.writeString(xmlPath, xmlContent);
        
        // Erstelle Output-PDF
        Path outputPath = tempDir.resolve("output.pdf");
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfWriter outWriter = new PdfWriter(outputPath.toFile());
        PdfDocument outDoc = new PdfDocument(reader, outWriter);
        
        // Bette XML ein
        embedder.embedXml(outDoc, xmlPath.toString());
        outDoc.close();
        
        // Verifiziere Ergebnis
        PdfReader resultReader = new PdfReader(outputPath.toFile());
        PdfDocument resultDoc = new PdfDocument(resultReader);
        
        // Prüfe XMP
        assertNotNull(resultDoc.getXmpMetadata(), "XMP Metadaten sollten vorhanden sein");
        
        // Prüfe eingebettete Datei
        PdfDictionary catalog = resultDoc.getCatalog().getPdfObject();
        PdfDictionary names = catalog.getAsDictionary(PdfName.Names);
        assertNotNull(names, "Names Dictionary sollte vorhanden sein");
        
        PdfDictionary embeddedFiles = names.getAsDictionary(PdfName.EmbeddedFiles);
        assertNotNull(embeddedFiles, "EmbeddedFiles sollte vorhanden sein");
        
        PdfArray namesArray = embeddedFiles.getAsArray(PdfName.Names);
        assertNotNull(namesArray, "Names Array sollte vorhanden sein");
        assertEquals(2, namesArray.size(), "Names Array sollte 2 Elemente haben (Name + FileSpec)");
        
        // Prüfe Dateiname
        PdfString fileName = namesArray.getAsString(0);
        assertEquals("factur-x.xml", fileName.getValue(), "Dateiname sollte factur-x.xml sein");
        
        // Prüfe FileSpec
        PdfDictionary fileSpec = namesArray.getAsDictionary(1);
        assertNotNull(fileSpec, "FileSpec sollte vorhanden sein");
        
        PdfString f = fileSpec.getAsString(PdfName.F);
        assertEquals("factur-x.xml", f.getValue(), "F sollte factur-x.xml sein");
        
        // Prüfe AFRelationship
        PdfName afRel = fileSpec.getAsName(new PdfName("AFRelationship"));
        assertEquals("Data", afRel.getValue(), "AFRelationship sollte Data sein");
        
        // Prüfe Medientyp
        PdfDictionary ef = fileSpec.getAsDictionary(PdfName.EF);
        PdfStream stream = ef.getAsStream(PdfName.F);
        PdfName subtype = stream.getAsName(PdfName.Subtype);
        assertEquals("text/xml", subtype.getValue(), "Subtype sollte text/xml sein");
        
        resultDoc.close();
    }
    
    @Test
    void testUpdateMetadataOnly(@TempDir Path tempDir) throws Exception {
        // Erstelle PDF mit bestehender eingebetteter Datei
        Path pdfPath = tempDir.resolve("existing.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Bette Datei mit falschem Namen ein
        byte[] dummyData = "test".getBytes();
        PdfStream embeddedStream = new PdfStream(dummyData);
        embeddedStream.put(PdfName.Type, PdfName.EmbeddedFile);
        embeddedStream.put(PdfName.Subtype, new PdfName("application/xml")); // Falscher Typ
        embeddedStream.makeIndirect(pdfDoc);
        
        PdfDictionary efDict = new PdfDictionary();
        efDict.put(PdfName.F, embeddedStream);
        
        PdfDictionary fileSpec = new PdfDictionary();
        fileSpec.put(PdfName.Type, PdfName.Filespec);
        fileSpec.put(PdfName.F, new PdfString("wrong-name.xml")); // Falscher Name
        fileSpec.put(new PdfName("UF"), new PdfString("wrong-name.xml"));
        fileSpec.put(PdfName.EF, efDict);
        fileSpec.makeIndirect(pdfDoc);
        
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        PdfDictionary names = new PdfDictionary();
        catalog.put(PdfName.Names, names);
        
        PdfDictionary embeddedFiles = new PdfDictionary();
        names.put(PdfName.EmbeddedFiles, embeddedFiles);
        
        PdfArray namesArray = new PdfArray();
        namesArray.add(new PdfString("wrong-name.xml"));
        namesArray.add(fileSpec);
        embeddedFiles.put(PdfName.Names, namesArray);
        
        pdfDoc.close();
        
        // Aktualisiere Metadaten
        Path outputPath = tempDir.resolve("updated.pdf");
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfWriter outWriter = new PdfWriter(outputPath.toFile());
        PdfDocument outDoc = new PdfDocument(reader, outWriter);
        
        embedder.updateMetadataOnly(outDoc);
        outDoc.close();
        
        // Verifiziere
        PdfReader resultReader = new PdfReader(outputPath.toFile());
        PdfDocument resultDoc = new PdfDocument(resultReader);
        
        // Prüfe dass Name geändert wurde
        PdfDictionary resultCatalog = resultDoc.getCatalog().getPdfObject();
        PdfDictionary resultNames = resultCatalog.getAsDictionary(PdfName.Names);
        PdfDictionary resultEmbedded = resultNames.getAsDictionary(PdfName.EmbeddedFiles);
        PdfArray resultArray = resultEmbedded.getAsArray(PdfName.Names);
        
        PdfString resultFileName = resultArray.getAsString(0);
        assertEquals("factur-x.xml", resultFileName.getValue(), 
                     "Dateiname sollte auf factur-x.xml geändert sein");
        
        // Prüfe dass Medientyp korrigiert wurde
        PdfDictionary resultFileSpec = resultArray.getAsDictionary(1);
        PdfDictionary resultEf = resultFileSpec.getAsDictionary(PdfName.EF);
        PdfStream resultStream = resultEf.getAsStream(PdfName.F);
        PdfName resultSubtype = resultStream.getAsName(PdfName.Subtype);
        assertEquals("text/xml", resultSubtype.getValue(), 
                     "Subtype sollte auf text/xml korrigiert sein");
        
        // Prüfe XMP wurde ersetzt
        assertNotNull(resultDoc.getXmpMetadata(), "XMP sollte vorhanden sein");
        String xmpString = new String(resultDoc.getXmpMetadata(), "UTF-8");
        assertTrue(xmpString.contains("factur-x.xml"), "XMP sollte factur-x.xml enthalten");
        
        resultDoc.close();
    }
    
    @Test
    void testUpdateMetadataOnlyWithCorrectName(@TempDir Path tempDir) throws Exception {
        // Erstelle PDF mit bereits korrektem Namen
        Path pdfPath = tempDir.resolve("correct.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        byte[] dummyData = "test".getBytes();
        PdfStream embeddedStream = new PdfStream(dummyData);
        embeddedStream.put(PdfName.Type, PdfName.EmbeddedFile);
        embeddedStream.put(PdfName.Subtype, new PdfName("text/xml"));
        embeddedStream.makeIndirect(pdfDoc);
        
        PdfDictionary efDict = new PdfDictionary();
        efDict.put(PdfName.F, embeddedStream);
        
        PdfDictionary fileSpec = new PdfDictionary();
        fileSpec.put(PdfName.Type, PdfName.Filespec);
        fileSpec.put(PdfName.F, new PdfString("factur-x.xml")); // Bereits korrekt
        fileSpec.put(new PdfName("UF"), new PdfString("factur-x.xml"));
        fileSpec.put(PdfName.EF, efDict);
        fileSpec.makeIndirect(pdfDoc);
        
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        PdfDictionary names = new PdfDictionary();
        catalog.put(PdfName.Names, names);
        
        PdfDictionary embeddedFiles = new PdfDictionary();
        names.put(PdfName.EmbeddedFiles, embeddedFiles);
        
        PdfArray namesArray = new PdfArray();
        namesArray.add(new PdfString("factur-x.xml"));
        namesArray.add(fileSpec);
        embeddedFiles.put(PdfName.Names, namesArray);
        
        pdfDoc.close();
        
        // Aktualisiere Metadaten (sollte Name nicht ändern)
        Path outputPath = tempDir.resolve("unchanged.pdf");
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfWriter outWriter = new PdfWriter(outputPath.toFile());
        PdfDocument outDoc = new PdfDocument(reader, outWriter);
        
        embedder.updateMetadataOnly(outDoc);
        outDoc.close();
        
        // Verifiziere - sollte funktionieren ohne Fehler
        PdfReader resultReader = new PdfReader(outputPath.toFile());
        PdfDocument resultDoc = new PdfDocument(resultReader);
        
        PdfDictionary resultCatalog = resultDoc.getCatalog().getPdfObject();
        PdfDictionary resultNames = resultCatalog.getAsDictionary(PdfName.Names);
        PdfDictionary resultEmbedded = resultNames.getAsDictionary(PdfName.EmbeddedFiles);
        PdfArray resultArray = resultEmbedded.getAsArray(PdfName.Names);
        
        PdfString resultFileName = resultArray.getAsString(0);
        assertEquals("factur-x.xml", resultFileName.getValue(), 
                     "Dateiname sollte factur-x.xml bleiben");
        
        resultDoc.close();
    }
}
