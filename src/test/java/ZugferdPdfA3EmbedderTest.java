import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ZugferdPdfA3EmbedderTest {
    
    @Test
    void testParseArgsWithAllParameters() {
        String[] args = {"-pdf", "input.pdf", "-xml", "invoice.xml", "-o", "output.pdf"};
        
        ZugferdPdfA3Embedder.CommandLineArgs result = ZugferdPdfA3Embedder.parseArgs(args);
        
        assertEquals("input.pdf", result.sourcePdf);
        assertEquals("invoice.xml", result.xmlPath);
        assertEquals("output.pdf", result.dest);
        assertFalse(result.showInfo);
    }
    
    @Test
    void testParseArgsWithInfoFlag() {
        String[] args = {"-pdf", "test.pdf", "-info"};
        
        ZugferdPdfA3Embedder.CommandLineArgs result = ZugferdPdfA3Embedder.parseArgs(args);
        
        assertEquals("test.pdf", result.sourcePdf);
        assertNull(result.xmlPath);
        assertNull(result.dest);
        assertTrue(result.showInfo);
    }
    
    @Test
    void testParseArgsWithoutXml() {
        String[] args = {"-pdf", "input.pdf", "-o", "output.pdf"};
        
        ZugferdPdfA3Embedder.CommandLineArgs result = ZugferdPdfA3Embedder.parseArgs(args);
        
        assertEquals("input.pdf", result.sourcePdf);
        assertNull(result.xmlPath);
        assertEquals("output.pdf", result.dest);
        assertFalse(result.showInfo);
    }
    
    @Test
    void testParseArgsEmpty() {
        String[] args = {};
        
        ZugferdPdfA3Embedder.CommandLineArgs result = ZugferdPdfA3Embedder.parseArgs(args);
        
        assertNull(result.sourcePdf);
        assertNull(result.xmlPath);
        assertNull(result.dest);
        assertFalse(result.showInfo);
    }
    
    @Test
    void testRunInfoModeWithoutPdf() {
        ByteArrayOutputStream errStream = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errStream));
        
        try {
            int exitCode = ZugferdPdfA3Embedder.runInfoMode(null);
            
            assertEquals(1, exitCode);
            String error = errStream.toString();
            assertTrue(error.contains("erforderlich"));
        } finally {
            System.setErr(originalErr);
        }
    }
    
    @Test
    void testRunInfoModeWithNonExistentPdf() {
        ByteArrayOutputStream errStream = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errStream));
        
        try {
            int exitCode = ZugferdPdfA3Embedder.runInfoMode("nonexistent.pdf");
            
            assertEquals(1, exitCode);
            String error = errStream.toString();
            assertTrue(error.contains("Fehler"));
        } finally {
            System.setErr(originalErr);
        }
    }
    
    @Test
    void testRunEmbedModeWithoutRequiredParams() {
        ByteArrayOutputStream errStream = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errStream));
        
        try {
            int exitCode = ZugferdPdfA3Embedder.runEmbedMode(null, null, null);
            
            assertEquals(1, exitCode);
            String error = errStream.toString();
            assertTrue(error.contains("erforderlich"));
        } finally {
            System.setErr(originalErr);
        }
    }
    
    @Test
    void testRunEmbedModeWithOnlyPdf() {
        ByteArrayOutputStream errStream = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errStream));
        
        try {
            int exitCode = ZugferdPdfA3Embedder.runEmbedMode("input.pdf", null, null);
            
            assertEquals(1, exitCode);
            String error = errStream.toString();
            assertTrue(error.contains("erforderlich"));
        } finally {
            System.setErr(originalErr);
        }
    }
    
    @Test
    void testRunEmbedModeWithNonExistentPdf() {
        ByteArrayOutputStream errStream = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errStream));
        
        try {
            int exitCode = ZugferdPdfA3Embedder.runEmbedMode(
                "nonexistent.pdf", "output.pdf", "test.xml");
            
            assertEquals(1, exitCode);
            String error = errStream.toString();
            assertTrue(error.contains("Fehler"));
        } finally {
            System.setErr(originalErr);
        }
    }
    
    @Test
    void testSetupUtf8Output() {
        // This test just ensures the method doesn't throw exceptions
        assertDoesNotThrow(() -> ZugferdPdfA3Embedder.setupUtf8Output());
    }
    
    @Test
    void testRunEmbedModeSuccess(@TempDir Path tempDir) throws Exception {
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
            int exitCode = ZugferdPdfA3Embedder.runEmbedMode(
                pdfPath.toString(), 
                outputPath.toString(), 
                xmlPath.toString());
            
            assertEquals(0, exitCode);
            String output = outputStream.toString();
            assertTrue(output.contains("Input PDF") || output.contains("erstellt"));
            assertTrue(Files.exists(outputPath));
        } finally {
            System.setOut(originalOut);
        }
    }
    
    @Test
    void testRunEmbedModeMetadataOnly(@TempDir Path tempDir) throws Exception {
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
            int exitCode = ZugferdPdfA3Embedder.runEmbedMode(
                pdfPath.toString(), 
                outputPath.toString(), 
                null);
            
            assertEquals(0, exitCode);
            String output = outputStream.toString();
            assertTrue(output.contains("XMP-Metadaten aktualisiert") || 
                       output.contains("Input PDF"));
            
            assertTrue(Files.exists(outputPath));
            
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
            assertEquals("factur-x.xml", resultFileName.getValue());
            
            resultDoc.close();
        } finally {
            System.setOut(originalOut);
        }
    }
    
    @Test
    void testRunInfoModeSuccess(@TempDir Path tempDir) throws Exception {
        // Erstelle Test-PDF
        Path pdfPath = tempDir.resolve("test.pdf");
        com.itextpdf.kernel.pdf.PdfWriter writer = 
            new com.itextpdf.kernel.pdf.PdfWriter(pdfPath.toFile());
        com.itextpdf.kernel.pdf.PdfDocument pdfDoc = 
            new com.itextpdf.kernel.pdf.PdfDocument(writer);
        pdfDoc.addNewPage();
        pdfDoc.close();
        
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(outputStream));
        
        try {
            int exitCode = ZugferdPdfA3Embedder.runInfoMode(pdfPath.toString());
            
            assertEquals(0, exitCode);
            String output = outputStream.toString();
            assertTrue(output.contains("PDF Analyse") || output.contains("Eingebettete Dateien"));
        } finally {
            System.setOut(originalOut);
        }
    }
}
