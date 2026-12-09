import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ToyDatasetFixture {

    public static ApplicantProfile makeProfile(
            String loanID, String gender, String married, String dependents,
            String education, String selfEmployed, Double applicantIncome,
            Double coApplicantIncome, Double loanAmount, Integer loanAmountTerm,
            Integer creditHistory, String propertyArea) {
        ApplicantProfile p = new ApplicantProfile();
        p.setLoanID(loanID);
        p.setGender(gender);
        p.setMarried(married);
        p.setDependents(dependents);
        p.setEducation(education);
        p.setSelfEmployed(selfEmployed);
        p.setApplicantIncome(applicantIncome);
        p.setCoApplicantIncome(coApplicantIncome);
        p.setLoanAmount(loanAmount);
        p.setLoanAmountTerm(loanAmountTerm);
        p.setCreditHistory(creditHistory);
        p.setPropertyArea(propertyArea);
        return p;
    }

    public static List<ApplicantProfile> buildProfiles() {
        List<ApplicantProfile> list = new ArrayList<>();
        // R0-R3: Approved (Credit_History = 1)
        list.add(makeProfile("LP000001", "Male",   "Yes", "0",  "Graduate",     "No",  5000.0, 1500.0, 150.0, 360, 1, "Urban"));
        list.add(makeProfile("LP000002", "Male",   "Yes", "1",  "Graduate",     "No",  4000.0, 2000.0, 120.0, 360, 1, "Urban"));
        list.add(makeProfile("LP000003", "Female", "No",  "0",  "Graduate",     "No",  6000.0,    0.0, 180.0, 360, 1, "Semiurban"));
        list.add(makeProfile("LP000004", "Male",   "Yes", "2",  "Graduate",     "Yes", 7000.0, 1000.0, 200.0, 360, 1, "Urban"));
        // R4-R7: Denied (Credit_History = 0)
        list.add(makeProfile("LP000005", "Male",   "No",  "0",  "Not Graduate", "No",  2500.0,    0.0, 100.0, 360, 0, "Rural"));
        list.add(makeProfile("LP000006", "Female", "No",  "1",  "Not Graduate", "No",  3000.0,  500.0, 110.0, 360, 0, "Rural"));
        list.add(makeProfile("LP000007", "Male",   "Yes", "3+", "Graduate",     "No",  3500.0,    0.0, 130.0, 180, 0, "Semiurban"));
        list.add(makeProfile("LP000008", "Female", "Yes", "0",  "Graduate",     "No",  5500.0, 1200.0, 160.0, 360, 0, "Urban"));
        return list;
    }

    public static List<Boolean> buildLabels() {
        return Arrays.asList(true, true, true, true, false, false, false, false);
    }
}
