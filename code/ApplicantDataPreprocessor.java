import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class ApplicantDataPreprocessor {
    private final Map<String, Double> numericMedians;
    private final Map<String, String> categoricalModes;
    private final Map<String, Map<String, Integer>> categoryCode;
    private final List<String> featureOrder;
    private boolean rulesLearned;

    public ApplicantDataPreprocessor() {
        this.numericMedians = new HashMap<>();
        this.categoricalModes = new HashMap<>();
        this.categoryCode = new HashMap<>();
        this.featureOrder = Arrays.asList(
            "Gender", "Married", "Dependents", "Education", "Self_Employed",
            "ApplicantIncome", "CoapplicantIncome", "LoanAmount",
            "Loan_Amount_Term", "Credit_History", "Property_Area"
        );
        this.rulesLearned = false;
    }

    public void learnPreprocessingRules(List<ApplicantProfile> trainingProfiles) {
        if (trainingProfiles == null || trainingProfiles.isEmpty()) {
            throw new IllegalArgumentException("Training profiles cannot be empty.");
        }

        numericMedians.clear();
        categoricalModes.clear();
        categoryCode.clear();

        List<Double> appIncomes = new ArrayList<>();
        List<Double> coappIncomes = new ArrayList<>();
        List<Double> loanAmounts = new ArrayList<>();
        List<Double> loanTerms = new ArrayList<>();
        List<Double> creditHistories = new ArrayList<>();

        List<String> genders = new ArrayList<>();
        List<String> marriedList = new ArrayList<>();
        List<String> dependentsList = new ArrayList<>();
        List<String> educations = new ArrayList<>();
        List<String> selfEmployedList = new ArrayList<>();
        List<String> propertyAreas = new ArrayList<>();

        for (ApplicantProfile p : trainingProfiles) {
            if (p == null) continue;
            if (p.getApplicantIncome() != null) appIncomes.add(p.getApplicantIncome());
            if (p.getCoApplicantIncome() != null) coappIncomes.add(p.getCoApplicantIncome());
            if (p.getLoanAmount() != null) loanAmounts.add(p.getLoanAmount());
            if (p.getLoanAmountTerm() != null) loanTerms.add(p.getLoanAmountTerm().doubleValue());
            if (p.getCreditHistory() != null) creditHistories.add(p.getCreditHistory().doubleValue());

            if (!isBlank(p.getGender())) genders.add(p.getGender().trim());
            if (!isBlank(p.getMarried())) marriedList.add(p.getMarried().trim());
            if (!isBlank(p.getDependents())) dependentsList.add(normalizeDependents(p.getDependents()));
            if (!isBlank(p.getEducation())) educations.add(p.getEducation().trim());
            if (!isBlank(p.getSelfEmployed())) selfEmployedList.add(p.getSelfEmployed().trim());
            if (!isBlank(p.getPropertyArea())) propertyAreas.add(p.getPropertyArea().trim());
        }

        numericMedians.put("ApplicantIncome", computeMedian(appIncomes, 0.0));
        numericMedians.put("CoapplicantIncome", computeMedian(coappIncomes, 0.0));
        numericMedians.put("LoanAmount", computeMedian(loanAmounts, 100.0));
        numericMedians.put("Loan_Amount_Term", computeMedian(loanTerms, 360.0));
        numericMedians.put("Credit_History", computeMedian(creditHistories, 1.0));

        categoricalModes.put("Gender", computeMode(genders, "Male"));
        categoricalModes.put("Married", computeMode(marriedList, "Yes"));
        categoricalModes.put("Dependents", computeMode(dependentsList, "0"));
        categoricalModes.put("Education", computeMode(educations, "Graduate"));
        categoricalModes.put("Self_Employed", computeMode(selfEmployedList, "No"));
        categoricalModes.put("Property_Area", computeMode(propertyAreas, "Semiurban"));

        categoryCode.put("Gender", buildCategoryMapping(genders, categoricalModes.get("Gender")));
        categoryCode.put("Married", buildCategoryMapping(marriedList, categoricalModes.get("Married")));
        categoryCode.put("Dependents", buildCategoryMapping(dependentsList, categoricalModes.get("Dependents")));
        categoryCode.put("Education", buildCategoryMapping(educations, categoricalModes.get("Education")));
        categoryCode.put("Self_Employed", buildCategoryMapping(selfEmployedList, categoricalModes.get("Self_Employed")));
        categoryCode.put("Property_Area", buildCategoryMapping(propertyAreas, categoricalModes.get("Property_Area")));

        rulesLearned = true;
    }

    public Set<String> getMissingFieldNames(ApplicantProfile profile) {
        Set<String> missing = new LinkedHashSet<>();
        if (profile == null) {
            missing.addAll(featureOrder);
            return missing;
        }
        if (isBlank(profile.getGender())) missing.add("Gender");
        if (isBlank(profile.getMarried())) missing.add("Married");
        if (isBlank(profile.getDependents())) missing.add("Dependents");
        if (isBlank(profile.getEducation())) missing.add("Education");
        if (isBlank(profile.getSelfEmployed())) missing.add("Self_Employed");
        if (profile.getApplicantIncome() == null) missing.add("ApplicantIncome");
        if (profile.getCoApplicantIncome() == null) missing.add("CoapplicantIncome");
        if (profile.getLoanAmount() == null) missing.add("LoanAmount");
        if (profile.getLoanAmountTerm() == null) missing.add("Loan_Amount_Term");
        if (profile.getCreditHistory() == null) missing.add("Credit_History");
        if (isBlank(profile.getPropertyArea())) missing.add("Property_Area");
        return missing;
    }

    public ApplicantProfile fillMissingValues(ApplicantProfile profile) {
        if (!rulesLearned) {
            throw new IllegalStateException("Preprocessing rules have not been learned yet.");
        }
        ApplicantProfile filled = (profile == null) ? new ApplicantProfile() : profile.copyProfile();

        if (isBlank(filled.getGender())) {
            filled.setGender(categoricalModes.get("Gender"));
        } else {
            filled.setGender(filled.getGender().trim());
        }

        if (isBlank(filled.getMarried())) {
            filled.setMarried(categoricalModes.get("Married"));
        } else {
            filled.setMarried(filled.getMarried().trim());
        }

        if (isBlank(filled.getDependents())) {
            filled.setDependents(categoricalModes.get("Dependents"));
        } else {
            filled.setDependents(normalizeDependents(filled.getDependents()));
        }

        if (isBlank(filled.getEducation())) {
            filled.setEducation(categoricalModes.get("Education"));
        } else {
            filled.setEducation(filled.getEducation().trim());
        }

        if (isBlank(filled.getSelfEmployed())) {
            filled.setSelfEmployed(categoricalModes.get("Self_Employed"));
        } else {
            filled.setSelfEmployed(filled.getSelfEmployed().trim());
        }

        if (filled.getApplicantIncome() == null) {
            filled.setApplicantIncome(numericMedians.get("ApplicantIncome"));
        }
        if (filled.getCoApplicantIncome() == null) {
            filled.setCoApplicantIncome(numericMedians.get("CoapplicantIncome"));
        }
        if (filled.getLoanAmount() == null) {
            filled.setLoanAmount(numericMedians.get("LoanAmount"));
        }
        if (filled.getLoanAmountTerm() == null) {
            filled.setLoanAmountTerm((int) Math.round(numericMedians.get("Loan_Amount_Term")));
        }
        if (filled.getCreditHistory() == null) {
            filled.setCreditHistory((int) Math.round(numericMedians.get("Credit_History")));
        }

        if (isBlank(filled.getPropertyArea())) {
            filled.setPropertyArea(categoricalModes.get("Property_Area"));
        } else {
            filled.setPropertyArea(filled.getPropertyArea().trim());
        }

        return filled;
    }

    public double[] convertProfileToFeatures(ApplicantProfile completedProfile) {
        if (!rulesLearned) {
            throw new IllegalStateException("Preprocessing rules have not been learned yet.");
        }
        ApplicantProfile safe = fillMissingValues(completedProfile);
        double[] features = new double[featureOrder.size()];

        features[0] = encodeCategory("Gender", safe.getGender());
        features[1] = encodeCategory("Married", safe.getMarried());
        features[2] = parseDependentsNumeric(safe.getDependents());
        features[3] = encodeCategory("Education", safe.getEducation());
        features[4] = encodeCategory("Self_Employed", safe.getSelfEmployed());
        features[5] = safe.getApplicantIncome();
        features[6] = safe.getCoApplicantIncome();
        features[7] = safe.getLoanAmount();
        features[8] = safe.getLoanAmountTerm().doubleValue();
        features[9] = safe.getCreditHistory().doubleValue();
        features[10] = encodeCategory("Property_Area", safe.getPropertyArea());

        return features;
    }

    public boolean hasLearnedRules() {
        return rulesLearned;
    }

    private double encodeCategory(String fieldName, String value) {
        Map<String, Integer> mapping = categoryCode.get(fieldName);
        if (mapping == null) return 0.0;
        Integer code = mapping.get(value);
        if (code != null) return code.doubleValue();
        String mode = categoricalModes.get(fieldName);
        Integer modeCode = mapping.get(mode);
        return (modeCode != null) ? modeCode.doubleValue() : 0.0;
    }

    private double parseDependentsNumeric(String dependents) {
        String normalized = normalizeDependents(dependents);
        try {
            return Double.parseDouble(normalized);
        } catch (NumberFormatException e) {
            return encodeCategory("Dependents", normalized);
        }
    }

    private static String normalizeDependents(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.equals("3+") ? "3" : trimmed;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static double computeMedian(List<Double> values, double fallback) {
        if (values.isEmpty()) return fallback;
        Collections.sort(values);
        int n = values.size();
        if (n % 2 == 1) {
            return values.get(n / 2);
        }
        return (values.get(n / 2 - 1) + values.get(n / 2)) / 2.0;
    }

    private static String computeMode(List<String> values, String fallback) {
        if (values.isEmpty()) return fallback;
        Map<String, Integer> counts = new HashMap<>();
        for (String v : values) {
            counts.put(v, counts.getOrDefault(v, 0) + 1);
        }
        String bestValue = fallback;
        int bestCount = -1;
        for (String key : new TreeSet<>(counts.keySet())) {
            int count = counts.get(key);
            if (count > bestCount) {
                bestCount = count;
                bestValue = key;
            }
        }
        return bestValue;
    }

    private static Map<String, Integer> buildCategoryMapping(List<String> values, String fallback) {
        TreeSet<String> unique = new TreeSet<>(values);
        if (unique.isEmpty() && fallback != null) {
            unique.add(fallback);
        }
        Map<String, Integer> mapping = new HashMap<>();
        int code = 0;
        for (String v : unique) {
            mapping.put(v, code++);
        }
        return mapping;
    }
}
