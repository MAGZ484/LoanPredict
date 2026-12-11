public class NFR1Benchmark {

    private static ApplicantProfile makeProfile(
            String gender, String married, String dependents, String education,
            String selfEmployed, Double appIncome, Double coappIncome,
            Double loanAmount, Integer loanTerm, Integer creditHistory, String propertyArea) {
        ApplicantProfile p = new ApplicantProfile();
        p.setGender(gender);
        p.setMarried(married);
        p.setDependents(dependents);
        p.setEducation(education);
        p.setSelfEmployed(selfEmployed);
        p.setApplicantIncome(appIncome);
        p.setCoApplicantIncome(coappIncome);
        p.setLoanAmount(loanAmount);
        p.setLoanAmountTerm(loanTerm);
        p.setCreditHistory(creditHistory);
        p.setPropertyArea(propertyArea);
        return p;
    }

    public static void main(String[] args) {
        // Offline preparation before accepting requests (per NFR1 spec)
        ApplicantDataPreprocessor preprocessor = new ApplicantDataPreprocessor();
        LoanDatabase db = new LoanDatabase(preprocessor);
        db.loadAndPrepareData("data/loan_data.csv", 0.20, 42L);

        RandomForest forest = new RandomForest(100, 10, 2, 3, 42L);
        forest.trainModel(db);

        AlternativeService altService = new AlternativeService(db);
        LoanController controller = new LoanController(forest, altService, preprocessor);

        // 8 complete valid profiles
        ApplicantProfile[] completeProfiles = new ApplicantProfile[] {
            makeProfile("Male",   "Yes", "0",  "Graduate",     "No",  5720.0,    0.0, 110.0, 360, 1, "Urban"),
            makeProfile("Female", "No",  "0",  "Graduate",     "No",  4500.0, 1500.0, 130.0, 360, 1, "Semiurban"),
            makeProfile("Male",   "Yes", "2",  "Graduate",     "Yes", 8000.0, 2000.0, 200.0, 360, 1, "Urban"),
            makeProfile("Male",   "No",  "1",  "Not Graduate", "No",  3200.0, 1200.0, 100.0, 360, 1, "Rural"),
            makeProfile("Female", "Yes", "1",  "Graduate",     "No",  6200.0, 1800.0, 160.0, 360, 1, "Semiurban"),
            makeProfile("Male",   "Yes", "3+", "Graduate",     "No",  9500.0,    0.0, 220.0, 180, 1, "Urban"),
            makeProfile("Female", "No",  "0",  "Not Graduate", "Yes", 2800.0,    0.0,  95.0, 360, 0, "Rural"),
            makeProfile("Male",   "Yes", "0",  "Graduate",     "No",  5000.0, 2500.0, 140.0, 360, 1, "Semiurban")
        };

        // 8 valid profile updates (modifying income, loan amount, or term)
        ApplicantProfile[] updatedProfiles = new ApplicantProfile[] {
            makeProfile("Male",   "Yes", "0",  "Graduate",     "No",  7000.0,    0.0, 110.0, 360, 1, "Urban"),
            makeProfile("Female", "No",  "0",  "Graduate",     "No",  4500.0, 1500.0, 180.0, 360, 1, "Semiurban"),
            makeProfile("Male",   "Yes", "2",  "Graduate",     "Yes", 8000.0, 2000.0, 150.0, 180, 1, "Urban"),
            makeProfile("Male",   "No",  "1",  "Not Graduate", "No",  4800.0, 1200.0, 100.0, 360, 1, "Rural"),
            makeProfile("Female", "Yes", "1",  "Graduate",     "No",  6200.0, 2400.0, 160.0, 360, 1, "Semiurban"),
            makeProfile("Male",   "Yes", "3+", "Graduate",     "No",  9500.0, 1000.0, 190.0, 360, 1, "Urban"),
            makeProfile("Female", "No",  "0",  "Not Graduate", "Yes", 4200.0, 1500.0,  95.0, 360, 1, "Rural"),
            makeProfile("Male",   "Yes", "0",  "Graduate",     "No",  6500.0, 2500.0, 120.0, 360, 1, "Semiurban")
        };

        // 4 valid submissions with permitted missing values
        ApplicantProfile[] missingValueProfiles = new ApplicantProfile[] {
            makeProfile("Male",   "Yes", "0",  "Graduate", "No",  null,   1000.0, 120.0, 360, 1,    "Urban"),
            makeProfile("Female", null,  "1",  "Graduate", "No",  5200.0,    0.0, 140.0, 360, null, "Semiurban"),
            makeProfile(null,     "No",  null, "Graduate", "Yes", 6000.0, null,   150.0, 360, 1,    "Rural"),
            makeProfile("Male",   "Yes", "2",  null,       null,  4800.0, 1200.0, 130.0, null, 1,   null)
        };

        System.out.println("=== NFR1 Response-Time Acceptance Benchmark ===");
        System.out.println("Configuration: 3 runs x 20 operations (8 complete, 8 updates, 4 missing-value) = 60 ops");
        System.out.println("Acceptance Threshold: Each run mean < 2000.00 ms (2.000 s)");
        System.out.println("---------------------------------------------------------------------");

        int totalOps = 0;
        int successfulOps = 0;
        double grandTotalMs = 0.0;
        boolean allRunsPassed = true;

        for (int run = 1; run <= 3; run++) {
            double runTotalMs = 0.0;
            double runMinMs = Double.POSITIVE_INFINITY;
            double runMaxMs = 0.0;
            int runSuccess = 0;

            // 1-8: Complete valid submissions
            for (int i = 0; i < 8; i++) {
                long start = System.nanoTime();
                String err = controller.validate(completeProfiles[i]);
                LoanAnalysisResult res = controller.submitApplication(completeProfiles[i]);
                LoanAnalysisResult alt = controller.requestHigherLoanOptions();
                long end = System.nanoTime();

                double elapsedMs = (end - start) / 1_000_000.0;
                runTotalMs += elapsedMs;
                runMinMs = Math.min(runMinMs, elapsedMs);
                runMaxMs = Math.max(runMaxMs, elapsedMs);
                totalOps++;
                if (err == null && res != null && alt != null) {
                    runSuccess++;
                    successfulOps++;
                }
            }

            // 9-16: Valid profile updates
            for (int i = 0; i < 8; i++) {
                long start = System.nanoTime();
                String err = controller.validate(updatedProfiles[i]);
                LoanAnalysisResult res = controller.updateApplication(updatedProfiles[i]);
                LoanAnalysisResult alt = controller.requestHigherLoanOptions();
                long end = System.nanoTime();

                double elapsedMs = (end - start) / 1_000_000.0;
                runTotalMs += elapsedMs;
                runMinMs = Math.min(runMinMs, elapsedMs);
                runMaxMs = Math.max(runMaxMs, elapsedMs);
                totalOps++;
                if (err == null && res != null && alt != null) {
                    runSuccess++;
                    successfulOps++;
                }
            }

            // 17-20: Valid submissions with permitted missing values
            for (int i = 0; i < 4; i++) {
                long start = System.nanoTime();
                String err = controller.validate(missingValueProfiles[i]);
                LoanAnalysisResult res = controller.submitApplication(missingValueProfiles[i]);
                LoanAnalysisResult alt = controller.requestHigherLoanOptions();
                long end = System.nanoTime();

                double elapsedMs = (end - start) / 1_000_000.0;
                runTotalMs += elapsedMs;
                runMinMs = Math.min(runMinMs, elapsedMs);
                runMaxMs = Math.max(runMaxMs, elapsedMs);
                totalOps++;
                if (err == null && res != null && alt != null) {
                    runSuccess++;
                    successfulOps++;
                }
            }

            double runMeanMs = runTotalMs / 20.0;
            grandTotalMs += runTotalMs;
            boolean runPassed = (runMeanMs < 2000.0) && (runSuccess == 20);
            if (!runPassed) allRunsPassed = false;

            System.out.printf("Run %d | Mean: %7.3f ms (%.6f s) | Min: %6.3f ms | Max: %7.3f ms | Complete: %d/20 | %s%n",
                run, runMeanMs, runMeanMs / 1000.0, runMinMs, runMaxMs, runSuccess,
                runPassed ? "PASS" : "FAIL");
        }

        double overallMeanMs = grandTotalMs / totalOps;
        System.out.println("---------------------------------------------------------------------");
        System.out.printf("Overall (60 ops) | Mean: %.3f ms (%.6f s) | Complete: %d/%d | Verdict: %s%n",
            overallMeanMs, overallMeanMs / 1000.0, successfulOps, totalOps,
            (allRunsPassed && successfulOps == 60) ? "PASS" : "FAIL");
    }
}
