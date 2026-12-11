# LoanPredict — Automated Loan Eligibility, What-If & Peer Benchmarking
**Team 9 (CS370):** Anthony, Mehraz, and Margaret  
LoanPredict is a Java desktop application built on a 4-tier layered architecture that predicts loan approval likelihood. Has features: real-time "What-If" parameter adjustments with closest-peer visual benchmarking, and surfaces higher historical loan options for approved applicants.

## Project Structure & File Paths
loanPredict/
├── README.md
├── .gitignore
├── Frontend/
│   ├── index.html
│   ├── app.js
│   ├── logo.png
│   ├── mock3.py
│   ├── styles3.css
│   ├── test3.py
├── code/
│   ├── Main.java
│   ├── LoanPredictUI.java
│   ├── LoanController.java
│   ├── LoanAnalysisResult.java
│   ├── SystemTest.java
│   ├── ApplicantProfile.java
│   ├── ApplicantDataPreprocessor.java
│   ├── RandomForest.java
│   ├── TreeNode.java
│   ├── AlternativeService.java
│   └── LoanDatabase.java
├── data/
│   └── loan_data.csv
└── tests/

## Commands
compiling -- javac *.java
system tests -- java SystemTest
launch -- java Main
WebServer -- cd code
java MainWeb ../data/loan_data.csv ../Frontend
