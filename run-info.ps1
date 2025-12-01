# UTF-8 Encoding für PowerShell-Konsole setzen
# WICHTIG: Verwende Windows Terminal oder stelle die PowerShell-Schriftart auf "Cascadia Mono" oder "Consolas" um
# für korrekte Darstellung von Umlauten

[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

# Codepage auf UTF-8 setzen
chcp 65001 > $null

Write-Host "Hinweis: Für korrekte Umlautdarstellung sollte die Konsolen-Schriftart auf 'Cascadia Mono', 'Consolas' oder 'Lucida Console' eingestellt sein." -ForegroundColor Yellow
Write-Host ""

# Java mit UTF-8 Encoding ausführen
java '-Dfile.encoding=UTF-8' -cp "target/classes;$HOME\.m2\repository\com\itextpdf\kernel\7.2.5\kernel-7.2.5.jar;$HOME\.m2\repository\com\itextpdf\pdfa\7.2.5\pdfa-7.2.5.jar;$HOME\.m2\repository\com\itextpdf\io\7.2.5\io-7.2.5.jar;$HOME\.m2\repository\org\slf4j\slf4j-api\2.0.9\slf4j-api-2.0.9.jar;$HOME\.m2\repository\org\slf4j\slf4j-simple\2.0.9\slf4j-simple-2.0.9.jar;$HOME\.m2\repository\com\itextpdf\commons\7.2.5\commons-7.2.5.jar" ZugferdPdfA3Embedder $args
