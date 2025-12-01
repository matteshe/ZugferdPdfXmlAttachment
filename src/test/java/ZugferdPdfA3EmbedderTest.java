import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ZugferdPdfA3EmbedderTest {
    
    // Info-Mode Test entfernt wegen System.exit() - wird durch Integration Tests abgedeckt
    
    // Test mit System.exit() entfernt - wird durch Integration Tests abgedeckt
    
    @Test
    void testMainWithEmbedMode(@TempDir Path tempDir) throws Exception {
        // Erstelle Test-PDF
        Path pdfPath = tempDir.resolve("input.pdf");
        com.itextpdf.kernel.pdf.PdfWriter writer = 
            new com.itextpdf.kernel.pdf.PdfWriter(pdfPath.toFile());
        com.itextpdf.kernel.pdf.PdfDocument pdfDoc = 
            new com.itextpdf.kernel.pdf.PdfDocument(writer);
        pdfDoc.addNewPage();
        pdfDoc.close();
        
        // Erstelle Test-XML
        Path xmlPath = tempDir.resolve("invoice.xml");
        Files.writeString(xmlPath, "<?xml version=\"1.0\"?><Invoice></Invoice>");
        
        Path outputPath = tempDir.resolve("output.pdf");
        
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(outputStream));
        
        try {
            String[] args = {
                "-pdf", pdfPath.toString(),
                "-xml", xmlPath.toString(),
                "-o", outputPath.toString()
            };
            
            ZugferdPdfA3Embedder.main(args);
            
            String output = outputStream.toString();
            assertTrue(output.contains("Input PDF") || output.contains("erstellt"),
                       "Sollte Erfolgsmeldung enthalten");
            
            // Prüfe dass Output-Datei existiert
            assertTrue(Files.exists(outputPath), "Output PDF sollte existieren");
        } finally {
            System.setOut(originalOut);
        }
    }
    
    @Test
    void testMainWithMetadataOnlyMode(@TempDir Path tempDir) throws Exception {
        // Erstelle Test-PDF mit eingebetteter Datei
        Path pdfPath = tempDir.resolve("existing.pdf");
        com.itextpdf.kernel.pdf.PdfWriter writer = 
            new com.itextpdf.kernel.pdf.PdfWriter(pdfPath.toFile());
        com.itextpdf.kernel.pdf.PdfDocument pdfDoc = 
            new com.itextpdf.kernel.pdf.PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Bette Datei ein
        byte[] xmlData = "test".getBytes();
        com.itextpdf.kernel.pdf.PdfStream embeddedStream = 
            new com.itextpdf.kernel.pdf.PdfStream(xmlData);
        embeddedStream.put(com.itextpdf.kernel.pdf.PdfName.Type, 
                          com.itextpdf.kernel.pdf.PdfName.EmbeddedFile);
        embeddedStream.put(com.itextpdf.kernel.pdf.PdfName.Subtype, 
                          new com.itextpdf.kernel.pdf.PdfName("application/xml"));
        embeddedStream.makeIndirect(pdfDoc);
        
        com.itextpdf.kernel.pdf.PdfDictionary efDict = 
            new com.itextpdf.kernel.pdf.PdfDictionary();
        efDict.put(com.itextpdf.kernel.pdf.PdfName.F, embeddedStream);
        
        com.itextpdf.kernel.pdf.PdfDictionary fileSpec = 
            new com.itextpdf.kernel.pdf.PdfDictionary();
        fileSpec.put(com.itextpdf.kernel.pdf.PdfName.Type, 
                    com.itextpdf.kernel.pdf.PdfName.Filespec);
        fileSpec.put(com.itextpdf.kernel.pdf.PdfName.F, 
                    new com.itextpdf.kernel.pdf.PdfString("old-name.xml"));
        fileSpec.put(new com.itextpdf.kernel.pdf.PdfName("UF"), 
                    new com.itextpdf.kernel.pdf.PdfString("old-name.xml"));
        fileSpec.put(com.itextpdf.kernel.pdf.PdfName.EF, efDict);
        fileSpec.makeIndirect(pdfDoc);
        
        com.itextpdf.kernel.pdf.PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        com.itextpdf.kernel.pdf.PdfDictionary names = 
            new com.itextpdf.kernel.pdf.PdfDictionary();
        catalog.put(com.itextpdf.kernel.pdf.PdfName.Names, names);
        
        com.itextpdf.kernel.pdf.PdfDictionary embeddedFiles = 
            new com.itextpdf.kernel.pdf.PdfDictionary();
        names.put(com.itextpdf.kernel.pdf.PdfName.EmbeddedFiles, embeddedFiles);
        
        com.itextpdf.kernel.pdf.PdfArray namesArray = 
            new com.itextpdf.kernel.pdf.PdfArray();
        namesArray.add(new com.itextpdf.kernel.pdf.PdfString("old-name.xml"));
        namesArray.add(fileSpec);
        embeddedFiles.put(com.itextpdf.kernel.pdf.PdfName.Names, namesArray);
        
        pdfDoc.close();
        
        Path outputPath = tempDir.resolve("updated.pdf");
        
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(outputStream));
        
        try {
            String[] args = {
                "-pdf", pdfPath.toString(),
                "-o", outputPath.toString()
            };
            
            ZugferdPdfA3Embedder.main(args);
            
            String output = outputStream.toString();
            assertTrue(output.contains("XMP-Metadaten aktualisiert") || 
                       output.contains("Input PDF"),
                       "Sollte Metadaten-Update-Meldung enthalten");
            
            assertTrue(Files.exists(outputPath), "Output PDF sollte existieren");
            
            // Verifiziere dass Änderungen vorgenommen wurden
            com.itextpdf.kernel.pdf.PdfReader reader = 
                new com.itextpdf.kernel.pdf.PdfReader(outputPath.toFile());
            com.itextpdf.kernel.pdf.PdfDocument resultDoc = 
                new com.itextpdf.kernel.pdf.PdfDocument(reader);
            
            com.itextpdf.kernel.pdf.PdfDictionary resultCatalog = 
                resultDoc.getCatalog().getPdfObject();
            com.itextpdf.kernel.pdf.PdfDictionary resultNames = 
                resultCatalog.getAsDictionary(com.itextpdf.kernel.pdf.PdfName.Names);
            com.itextpdf.kernel.pdf.PdfDictionary resultEmbedded = 
                resultNames.getAsDictionary(com.itextpdf.kernel.pdf.PdfName.EmbeddedFiles);
            com.itextpdf.kernel.pdf.PdfArray resultArray = 
                resultEmbedded.getAsArray(com.itextpdf.kernel.pdf.PdfName.Names);
            
            com.itextpdf.kernel.pdf.PdfString resultFileName = resultArray.getAsString(0);
            assertEquals("factur-x.xml", resultFileName.getValue(),
                        "Dateiname sollte auf factur-x.xml geändert sein");
            
            resultDoc.close();
        } finally {
            System.setOut(originalOut);
        }
    }
}
