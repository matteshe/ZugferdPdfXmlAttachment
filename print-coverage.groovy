// Script to print JaCoCo coverage summary from CSV file
def csvFile = new File(project.build.directory + '/site/jacoco/jacoco.csv')

if (!csvFile.exists()) {
    println "[INFO] Coverage report not yet generated"
    return
}

println ""
println "=========================================="
println "       CODE COVERAGE SUMMARY"
println "=========================================="

def lines = csvFile.readLines()
if (lines.size() < 2) {
    println "No coverage data available"
    return
}

// Parse CSV header to find column indices
def header = lines[0].split(',')
def instructionMissedIdx = header.findIndexOf { it == 'INSTRUCTION_MISSED' }
def instructionCoveredIdx = header.findIndexOf { it == 'INSTRUCTION_COVERED' }
def branchMissedIdx = header.findIndexOf { it == 'BRANCH_MISSED' }
def branchCoveredIdx = header.findIndexOf { it == 'BRANCH_COVERED' }
def lineMissedIdx = header.findIndexOf { it == 'LINE_MISSED' }
def lineCoveredIdx = header.findIndexOf { it == 'LINE_COVERED' }
def classIdx = header.findIndexOf { it == 'CLASS' }

def totalInstructionMissed = 0
def totalInstructionCovered = 0
def totalBranchMissed = 0
def totalBranchCovered = 0
def totalLineMissed = 0
def totalLineCovered = 0

// Parse data rows (skip header and total row)
for (int i = 1; i < lines.size(); i++) {
    def cols = lines[i].split(',')
    def className = cols[classIdx]
    
    // Skip the total row
    if (className == '' || className.startsWith('Total')) {
        continue
    }
    
    def instructionMissed = cols[instructionMissedIdx] as int
    def instructionCovered = cols[instructionCoveredIdx] as int
    def branchMissed = cols[branchMissedIdx] as int
    def branchCovered = cols[branchCoveredIdx] as int
    def lineMissed = cols[lineMissedIdx] as int
    def lineCovered = cols[lineCoveredIdx] as int
    
    totalInstructionMissed += instructionMissed
    totalInstructionCovered += instructionCovered
    totalBranchMissed += branchMissed
    totalBranchCovered += branchCovered
    totalLineMissed += lineMissed
    totalLineCovered += lineCovered
    
    // Print per-class coverage
    def lineTotal = lineMissed + lineCovered
    def lineCoverage = lineTotal > 0 ? (lineCovered * 100.0 / lineTotal) : 0
    def simpleClassName = className.substring(className.lastIndexOf('/') + 1)
    
    println String.format("  %-35s: %5.1f%% (%d/%d lines)", 
        simpleClassName, lineCoverage, lineCovered, lineTotal)
}

println "------------------------------------------"

// Calculate totals
def totalInstructions = totalInstructionMissed + totalInstructionCovered
def instructionCoverage = totalInstructions > 0 ? (totalInstructionCovered * 100.0 / totalInstructions) : 0

def totalBranches = totalBranchMissed + totalBranchCovered
def branchCoverage = totalBranches > 0 ? (totalBranchCovered * 100.0 / totalBranches) : 0

def totalLines = totalLineMissed + totalLineCovered
def lineCoverage = totalLines > 0 ? (totalLineCovered * 100.0 / totalLines) : 0

println String.format("  Instructions: %5.1f%% (%d/%d)", instructionCoverage, totalInstructionCovered, totalInstructions)
println String.format("  Branches:     %5.1f%% (%d/%d)", branchCoverage, totalBranchCovered, totalBranches)
println String.format("  Lines:        %5.1f%% (%d/%d)", lineCoverage, totalLineCovered, totalLines)

println "=========================================="
println ""

// Set property for downstream checks
project.properties.setProperty('jacoco.line.coverage', String.format("%.1f", lineCoverage))
