import com.itextpdf.kernel.pdf.*;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;

/**
 * Hauptklasse für ZUGFeRD PDF/A-3 Embedder.
 * Bietet CLI-Interface für XML-Einbettung, Metadaten-Update und Info-Anzeige.
 */
public class ZugferdPdfA3Embedder {
    
    /**
     * Parst Command-Line-Argumente und gibt die Parameter zurück.
     */
    static CommandLineArgs parseArgs(String[] args) {
        CommandLineArgs result = new CommandLineArgs();
        
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-pdf") && i + 1 < args.length) {
                result.sourcePdf = args[++i];
            } else if (args[i].equals("-xml") && i + 1 < args.length) {
                result.xmlPath = args[++i];
            } else if (args[i].equals("-o") && i + 1 < args.length) {
                result.dest = args[++i];
            } else if (args[i].equals("-info")) {
                result.showInfo = true;
            }
        }
        
        return result;
    }
    
    /**
     * Führt den Info-Modus aus.
     * @return Exit-Code (0 = Erfolg, 1 = Fehler)
     */
    static int runInfoMode(String sourcePdf) {
        if (sourcePdf == null) {
            System.err.println("Fehler: Parameter -pdf ist erforderlich fuer -info!");
            System.err.println("Verwendung: java ZugferdPdfA3Embedder -pdf <input.pdf> -info");
            return 1;
        }
        
        try {
            PdfReader reader = new PdfReader(sourcePdf);
            PdfDocument pdfDoc = new PdfDocument(reader);
            
            PdfInfoDisplay infoDisplay = new PdfInfoDisplay();
            infoDisplay.displayAllInfo(pdfDoc, sourcePdf);
            
            pdfDoc.close();
            return 0;
        } catch (Exception e) {
            System.err.println("Fehler beim Lesen der PDF-Datei: " + e.getMessage());
            e.printStackTrace();
            return 1;
        }
    }
    
    /**
     * Führt den Embed/Update-Modus aus.
     * @return Exit-Code (0 = Erfolg, 1 = Fehler)
     */
    static int runEmbedMode(String sourcePdf, String dest, String xmlPath) {
        if (sourcePdf == null || dest == null) {
            System.err.println("Fehler: Parameter -pdf und -o sind erforderlich!");
            System.err.println("Verwendung: java ZugferdPdfA3Embedder -pdf <input.pdf> [-xml <invoice.xml>] -o <output.pdf>");
            System.err.println("           java ZugferdPdfA3Embedder -pdf <input.pdf> -info");
            return 1;
        }

        System.out.println("Input PDF: " + sourcePdf);
        if (xmlPath != null) {
            System.out.println("Input XML: " + xmlPath);
        } else {
            System.out.println("Input XML: (keine - nur XMP-Metadaten werden aktualisiert)");
        }
        System.out.println("Output PDF: " + dest);

        try {
            PdfReader reader = new PdfReader(sourcePdf);
            PdfWriter writer = new PdfWriter(dest);
            PdfDocument pdfDoc = new PdfDocument(reader, writer);

            PdfEmbedder embedder = new PdfEmbedder();
            
            if (xmlPath != null) {
                embedder.embedXml(pdfDoc, xmlPath);
                System.out.println("PDF/A-3 mit ZUGFeRD XML erstellt: " + dest);
            } else {
                embedder.updateMetadataOnly(pdfDoc);
                System.out.println("PDF mit XMP-Metadaten aktualisiert: " + dest);
            }

            pdfDoc.close();
            return 0;
        } catch (Exception e) {
            System.err.println("Fehler: " + e.getMessage());
            e.printStackTrace();
            return 1;
        }
    }
    
    public static void main(String[] args) {
        // Setze Konsolen-Ausgabe auf UTF-8 für korrekte Darstellung von Umlauten
        setupUtf8Output();
        
        CommandLineArgs cmdArgs = parseArgs(args);
        
        int exitCode;
        if (cmdArgs.showInfo) {
            exitCode = runInfoMode(cmdArgs.sourcePdf);
        } else {
            exitCode = runEmbedMode(cmdArgs.sourcePdf, cmdArgs.dest, cmdArgs.xmlPath);
        }
        
        System.exit(exitCode);
    }
    
    /**
     * Setzt UTF-8 als Konsolen-Encoding.
     */
    static void setupUtf8Output() {
        try {
            System.setOut(new PrintStream(System.out, true, "UTF-8"));
            System.setErr(new PrintStream(System.err, true, "UTF-8"));
        } catch (UnsupportedEncodingException e) {
            // Fallback auf Standard-Encoding
        }
    }
    
    /**
     * Command-Line-Argumente Container.
     */
    static class CommandLineArgs {
        String sourcePdf;
        String dest;
        String xmlPath;
        boolean showInfo;
    }
}
