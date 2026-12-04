public class ApplicantProfile {
    private String loanID;
    private String gender;
    private String married;
    private String dependents;
    private String education;
    private String selfEmployed;
    private Double applicantIncome;
    private Double coApplicantIncome;
    private Double loanAmount;
    private Integer loanAmountTerm;
    private Integer creditHistory;
    private String propertyArea;

    public ApplicantProfile() {}

    public ApplicantProfile(ApplicantProfile profile) {
        if (profile == null) return;
        this.loanID = profile.loanID;
        this.gender = profile.gender;
        this.married = profile.married;
        this.dependents = profile.dependents;
        this.education = profile.education;
        this.selfEmployed = profile.selfEmployed;
        this.applicantIncome = profile.applicantIncome;
        this.coApplicantIncome = profile.coApplicantIncome;
        this.loanAmount = profile.loanAmount;
        this.loanAmountTerm = profile.loanAmountTerm;
        this.creditHistory = profile.creditHistory;
        this.propertyArea = profile.propertyArea;
    }

    public ApplicantProfile copyProfile() { return new ApplicantProfile(this); }

    public String getLoanID() { return loanID; }
    public void setLoanID(String loanID) { this.loanID = loanID; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getMarried() { return married; }
    public void setMarried(String married) { this.married = married; }

    public String getDependents() { return dependents; }
    public void setDependents(String dependents) { this.dependents = dependents; }

    public String getEducation() { return education; }
    public void setEducation(String education) { this.education = education; }

    public String getSelfEmployed() { return selfEmployed; }
    public void setSelfEmployed(String selfEmployed) { this.selfEmployed = selfEmployed; }

    public Double getApplicantIncome() { return applicantIncome; }
    public void setApplicantIncome(Double applicantIncome) { this.applicantIncome = applicantIncome; }

    public Double getCoApplicantIncome() { return coApplicantIncome; }
    public void setCoApplicantIncome(Double coApplicantIncome) { this.coApplicantIncome = coApplicantIncome; }

    public Double getLoanAmount() { return loanAmount; }
    public void setLoanAmount(Double loanAmount) { this.loanAmount = loanAmount; }

    public Integer getLoanAmountTerm() { return loanAmountTerm; }
    public void setLoanAmountTerm(Integer loanAmountTerm) { this.loanAmountTerm = loanAmountTerm; }

    public Integer getCreditHistory() { return creditHistory; }
    public void setCreditHistory(Integer creditHistory) { this.creditHistory = creditHistory; }

    public String getPropertyArea() { return propertyArea; }
    public void setPropertyArea(String propertyArea) { this.propertyArea = propertyArea; }
}
