import com.itextpdf.kernel.pdf.*;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;

/**
 * Hauptklasse für ZUGFeRD PDF/A-3 Embedder.
 * Bietet CLI-Interface für XML-Einbettung, Metadaten-Update und Info-Anzeige.
 */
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
                
                PdfInfoDisplay infoDisplay = new PdfInfoDisplay();
                infoDisplay.displayAllInfo(pdfDoc, sourcePdf);
                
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

            PdfEmbedder embedder = new PdfEmbedder();
            
            // XML-Datei einbetten oder nur Metadaten aktualisieren
            if (xmlPath != null) {
                embedder.embedXml(pdfDoc, xmlPath);
                System.out.println("PDF/A-3 mit ZUGFeRD XML erstellt: " + dest);
            } else {
                embedder.updateMetadataOnly(pdfDoc);
                System.out.println("PDF mit XMP-Metadaten aktualisiert: " + dest);
            }

            pdfDoc.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
