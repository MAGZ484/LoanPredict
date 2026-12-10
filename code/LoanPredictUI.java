import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.Map;

public class LoanPredictUI extends JFrame {
    private final LoanController controller;

    // FR1 Form Inputs
    private JTextField loanIdField;
    private JComboBox<String> genderBox, marriedBox, dependentsBox, educationBox, selfEmployedBox, propertyBox, creditBox;
    private JTextField incomeField, coIncomeField, loanAmountField, loanTermField;
    private JButton submitBtn;

    // Status & Result Displays
    private JLabel statusBannerLabel;
    private JLabel originalResultLabel;
    private JLabel currentResultLabel;
    private JLabel estimatedFieldsLabel;

    // FR2 What-If Controls & Chart
    private JSlider incomeSlider;
    private JSlider loanSlider;
    private JLabel sliderReadoutLabel;
    private PeerComparisonChartPanel chartPanel;
    private JLabel peerStatusLabel;

    // FR3 Alternative Loan Controls
    private JButton exploreHigherBtn;
    private JTextArea suggestionArea;

    private boolean isUpdatingSliders = false;

    public LoanPredictUI(LoanController controller) {
        this.controller = controller;
        setTitle("LoanPredict — Automated Eligibility, What-If & Peer Benchmarking");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1120, 740);
        setLocationRelativeTo(null);
        initComponents();
    }

    private void initComponents() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(new EmptyBorder(12, 12, 12, 12));
        setContentPane(root);

        statusBannerLabel = new JLabel("Enter applicant details and click 'Check Eligibility'. Leave optional fields blank to test imputation.");
        statusBannerLabel.setOpaque(true);
        statusBannerLabel.setBackground(new Color(232, 240, 254));
        statusBannerLabel.setForeground(new Color(25, 60, 120));
        statusBannerLabel.setBorder(new EmptyBorder(8, 12, 8, 12));
        statusBannerLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        root.add(statusBannerLabel, BorderLayout.NORTH);

        JPanel formPanel = createIntakeFormPanel();
        root.add(formPanel, BorderLayout.WEST);

        JPanel rightPanel = new JPanel(new BorderLayout(10, 10));
        rightPanel.add(createVerdictSummaryPanel(), BorderLayout.NORTH);
        rightPanel.add(createWhatIfAndChartPanel(), BorderLayout.CENTER);
        rightPanel.add(createAlternativeLoanPanel(), BorderLayout.SOUTH);
        root.add(rightPanel, BorderLayout.CENTER);
    }

    private JPanel createIntakeFormPanel() {
        JPanel panel = new JPanel(new GridLayout(13, 2, 6, 8));
        panel.setPreferredSize(new Dimension(340, 0));
        panel.setBorder(new TitledBorder("FR1: Applicant Profile Intake"));

        loanIdField = new JTextField("LP001015");
        genderBox = new JComboBox<>(new String[]{"Male", "Female", ""});
        marriedBox = new JComboBox<>(new String[]{"Yes", "No", ""});
        dependentsBox = new JComboBox<>(new String[]{"0", "1", "2", "3+", ""});
        educationBox = new JComboBox<>(new String[]{"Graduate", "Not Graduate", ""});
        selfEmployedBox = new JComboBox<>(new String[]{"No", "Yes", ""});
        propertyBox = new JComboBox<>(new String[]{"Urban", "Semiurban", "Rural", ""});
        creditBox = new JComboBox<>(new String[]{"1", "0", ""});

        incomeField = new JTextField("5720");
        coIncomeField = new JTextField("0");
        loanAmountField = new JTextField("110");
        loanTermField = new JTextField("360");

        panel.add(new JLabel("Loan ID:")); panel.add(loanIdField);
        panel.add(new JLabel("Gender:")); panel.add(genderBox);
        panel.add(new JLabel("Married:")); panel.add(marriedBox);
        panel.add(new JLabel("Dependents:")); panel.add(dependentsBox);
        panel.add(new JLabel("Education:")); panel.add(educationBox);
        panel.add(new JLabel("Self Employed:")); panel.add(selfEmployedBox);
        panel.add(new JLabel("Applicant Income ($):")); panel.add(incomeField);
        panel.add(new JLabel("Coapplicant Income ($):")); panel.add(coIncomeField);
        panel.add(new JLabel("Loan Amount ($k):")); panel.add(loanAmountField);
        panel.add(new JLabel("Loan Term (Months):")); panel.add(loanTermField);
        panel.add(new JLabel("Credit History (1/0):")); panel.add(creditBox);
        panel.add(new JLabel("Property Area:")); panel.add(propertyBox);

        submitBtn = new JButton("Check Eligibility");
        submitBtn.setBackground(new Color(30, 115, 190));
        submitBtn.setForeground(Color.WHITE);
        submitBtn.setFont(new Font("SansSerif", Font.BOLD, 13));
        submitBtn.addActionListener(e -> handleInitialSubmit());

        panel.add(new JLabel(""));
        panel.add(submitBtn);
        return panel;
    }

    private JPanel createVerdictSummaryPanel() {
        JPanel panel = new JPanel(new GridLayout(3, 1, 4, 4));
        panel.setBorder(new TitledBorder("Prediction Summary & Audit Flags"));

        originalResultLabel = new JLabel("Baseline Prediction: —");
        originalResultLabel.setFont(new Font("SansSerif", Font.BOLD, 14));

        currentResultLabel = new JLabel("Current What-If Prediction: —");
        currentResultLabel.setFont(new Font("SansSerif", Font.BOLD, 14));

        estimatedFieldsLabel = new JLabel("Imputed (Estimated) Fields: None");
        estimatedFieldsLabel.setForeground(Color.DARK_GRAY);

        panel.add(originalResultLabel);
        panel.add(currentResultLabel);
        panel.add(estimatedFieldsLabel);
        return panel;
    }

    private JPanel createWhatIfAndChartPanel() {
        JPanel container = new JPanel(new BorderLayout(8, 8));
        container.setBorder(new TitledBorder("FR2: Interactive 'What-If' Analysis & Closest Approved Peer (d <= 0.15)"));

        JPanel sliderBox = new JPanel(new GridLayout(3, 1, 4, 4));
        incomeSlider = new JSlider(0, 20000, 5720);
        incomeSlider.setMajorTickSpacing(5000);
        incomeSlider.setPaintTicks(true);
        incomeSlider.setEnabled(false);

        loanSlider = new JSlider(10, 500, 110);
        loanSlider.setMajorTickSpacing(100);
        loanSlider.setPaintTicks(true);
        loanSlider.setEnabled(false);

        sliderReadoutLabel = new JLabel("Adjust sliders after initial prediction: Income = $5,720 | Loan = $110k");

        incomeSlider.addChangeListener(e -> {
            if (!isUpdatingSliders && !incomeSlider.getValueIsAdjusting()) {
                handleSliderUpdate();
            }
        });
        loanSlider.addChangeListener(e -> {
            if (!isUpdatingSliders && !loanSlider.getValueIsAdjusting()) {
                handleSliderUpdate();
            }
        });

        JPanel row1 = new JPanel(new BorderLayout());
        row1.add(new JLabel("Applicant Income ($): "), BorderLayout.WEST);
        row1.add(incomeSlider, BorderLayout.CENTER);

        JPanel row2 = new JPanel(new BorderLayout());
        row2.add(new JLabel("Loan Amount ($k):    "), BorderLayout.WEST);
        row2.add(loanSlider, BorderLayout.CENTER);

        sliderBox.add(sliderReadoutLabel);
        sliderBox.add(row1);
        sliderBox.add(row2);

        chartPanel = new PeerComparisonChartPanel();
        peerStatusLabel = new JLabel("Submit a profile to view closest historical approved peer comparison.");
        peerStatusLabel.setHorizontalAlignment(SwingConstants.CENTER);

        container.add(sliderBox, BorderLayout.NORTH);
        container.add(chartPanel, BorderLayout.CENTER);
        container.add(peerStatusLabel, BorderLayout.SOUTH);
        return container;
    }

    private JPanel createAlternativeLoanPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(new TitledBorder("FR3: Higher Loan Amount Historical Suggestion"));

        exploreHigherBtn = new JButton("Explore Higher Options");
        exploreHigherBtn.setEnabled(false);
        exploreHigherBtn.addActionListener(e -> handleExploreHigherOptions());

        suggestionArea = new JTextArea(3, 40);
        suggestionArea.setEditable(false);
        suggestionArea.setLineWrap(true);
        suggestionArea.setWrapStyleWord(true);
        suggestionArea.setText("Available after receiving an Approved prediction.");

        panel.add(exploreHigherBtn, BorderLayout.WEST);
        panel.add(new JScrollPane(suggestionArea), BorderLayout.CENTER);
        return panel;
    }

    private ApplicantProfile buildProfileFromForm() throws NumberFormatException {
        ApplicantProfile profile = new ApplicantProfile();
        profile.setLoanID(emptyToNull(loanIdField.getText()));
        profile.setGender(emptyToNull((String) genderBox.getSelectedItem()));
        profile.setMarried(emptyToNull((String) marriedBox.getSelectedItem()));
        profile.setDependents(emptyToNull((String) dependentsBox.getSelectedItem()));
        profile.setEducation(emptyToNull((String) educationBox.getSelectedItem()));
        profile.setSelfEmployed(emptyToNull((String) selfEmployedBox.getSelectedItem()));
        profile.setApplicantIncome(parseNullableDouble(incomeField.getText()));
        profile.setCoApplicantIncome(parseNullableDouble(coIncomeField.getText()));
        profile.setLoanAmount(parseNullableDouble(loanAmountField.getText()));
        profile.setLoanAmountTerm(parseNullableInt(loanTermField.getText()));
        profile.setCreditHistory(parseNullableInt((String) creditBox.getSelectedItem()));
        profile.setPropertyArea(emptyToNull((String) propertyBox.getSelectedItem()));
        return profile;
    }

    private void handleInitialSubmit() {
        try {
            ApplicantProfile profile = buildProfileFromForm();
            LoanAnalysisResult res = controller.submitApplication(profile);

            if (!res.isValid()) {
                showErrorBanner(res.getErrorMessage());
                return;
            }

            showSuccessBanner("Prediction complete (Educational estimate only — not a formal lender guarantee).");
            updateResultDisplay(res, true);

            isUpdatingSliders = true;
            ApplicantProfile analyzed = res.getAnalyzedProfile();
            incomeSlider.setValue(analyzed.getApplicantIncome().intValue());
            loanSlider.setValue(analyzed.getLoanAmount().intValue());
            incomeSlider.setEnabled(true);
            loanSlider.setEnabled(true);
            exploreHigherBtn.setEnabled(true);
            isUpdatingSliders = false;

            sliderReadoutLabel.setText(String.format("What-If Controls: Income = $%.0f | Loan = $%.0fk",
                    analyzed.getApplicantIncome(), analyzed.getLoanAmount()));
            suggestionArea.setText("Click 'Explore Higher Options' to check similar historical approved loans.");

        } catch (NumberFormatException ex) {
            showErrorBanner("Invalid numeric input format. Please enter valid numbers or leave optional fields blank.");
        }
    }

    private void handleSliderUpdate() {
        LoanAnalysisResult prev = controller.getCurrentResult();
        if (prev == null || !prev.isValid()) return;

        ApplicantProfile modified = prev.getAnalyzedProfile().copyProfile();
        double newIncome = incomeSlider.getValue();
        double newLoan = loanSlider.getValue();
        modified.setApplicantIncome(newIncome);
        modified.setLoanAmount(newLoan);

        sliderReadoutLabel.setText(String.format("What-If Controls: Income = $%.0f | Loan = $%.0fk", newIncome, newLoan));

        LoanAnalysisResult updated = controller.updateApplication(modified);
        if (!updated.isValid()) {
            showErrorBanner(updated.getErrorMessage());
            return;
        }

        showSuccessBanner("What-If simulation updated while preserving your original baseline prediction.");
        updateResultDisplay(updated, false);
    }

    private void handleExploreHigherOptions() {
        LoanAnalysisResult res = controller.requestHigherLoanOptions();
        if (!res.isValid()) {
            showErrorBanner(res.getErrorMessage());
            return;
        }

        if (res.getSuggestedLoanAmount() != null) {
            suggestionArea.setText(String.format(
                "Historical Suggestion: Similar approved applicants received up to $%.1fk over a %d-month term.\n" +
                "Disclaimer: %s",
                res.getSuggestedLoanAmount(),
                res.getSuggestedLoanTerm(),
                res.getSuggestionMessage()
            ));
        } else {
            suggestionArea.setText(res.getSuggestionMessage());
        }
    }

    private void updateResultDisplay(LoanAnalysisResult res, boolean isBaseline) {
        String verdictText = String.format("%s (Approval Probability: %.1f%%)",
                res.isApproved() ? "APPROVED" : "NOT APPROVED",
                res.getApprovalProbability() * 100.0);

        if (isBaseline) {
            originalResultLabel.setText("Baseline Prediction: " + verdictText);
            originalResultLabel.setForeground(res.isApproved() ? new Color(0, 128, 0) : new Color(180, 0, 0));
        }
        currentResultLabel.setText("Current What-If Prediction: " + verdictText);
        currentResultLabel.setForeground(res.isApproved() ? new Color(0, 128, 0) : new Color(180, 0, 0));

        if (res.getEstimatedFields().isEmpty()) {
            estimatedFieldsLabel.setText("Imputed (Estimated) Fields: None");
        } else {
            estimatedFieldsLabel.setText("Imputed (Estimated) Fields: " + String.join(", ", res.getEstimatedFields()));
        }

        if (res.getClosestPeerMetrics() != null) {
            chartPanel.setChartData(res.getAnalyzedProfile(), res.getClosestPeerMetrics());
            peerStatusLabel.setText(res.getPeerComparisonMessage());
        } else {
            chartPanel.clearData();
            peerStatusLabel.setText(res.getPeerComparisonMessage() != null
                    ? res.getPeerComparisonMessage()
                    : "No reasonably close approved applicant was found");
        }
    }

    private void showErrorBanner(String msg) {
        statusBannerLabel.setBackground(new Color(253, 232, 232));
        statusBannerLabel.setForeground(new Color(160, 20, 20));
        statusBannerLabel.setText("Validation Error: " + msg);
    }

    private void showSuccessBanner(String msg) {
        statusBannerLabel.setBackground(new Color(230, 244, 234));
        statusBannerLabel.setForeground(new Color(20, 110, 50));
        statusBannerLabel.setText(msg);
    }

    private String emptyToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s.trim();
    }

    private Double parseNullableDouble(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        return Double.parseDouble(text.trim());
    }

    private Integer parseNullableInt(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        return Integer.parseInt(text.trim());
    }

    private static class PeerComparisonChartPanel extends JPanel {
        private ApplicantProfile user;
        private Map<String, Double> peer;

        public void setChartData(ApplicantProfile user, Map<String, Double> peer) {
            this.user = user;
            this.peer = peer;
            repaint();
        }

        public void clearData() {
            this.user = null;
            this.peer = null;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (user == null || peer == null) return;

            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            String[] labels = {"Applicant Income ($)", "Loan Amount ($k)", "Term (Months)"};
            double[] userVals = {
                user.getApplicantIncome(),
                user.getLoanAmount(),
                user.getLoanAmountTerm()
            };
            double[] peerVals = {
                peer.getOrDefault("ApplicantIncome", 0.0),
                peer.getOrDefault("LoanAmount", 0.0),
                peer.getOrDefault("Loan_Amount_Term", 0.0)
            };

            int w = getWidth();
            int h = getHeight();
            int baseLine = h - 45;
            int maxBarHeight = h - 90;
            int groupWidth = w / labels.length;

            g2.setColor(new Color(45, 125, 210));
            g2.fillRect(20, 12, 14, 14);
            g2.setColor(Color.BLACK);
            g2.drawString("You (Current)", 40, 24);

            g2.setColor(new Color(50, 168, 82));
            g2.fillRect(140, 12, 14, 14);
            g2.setColor(Color.BLACK);
            g2.drawString("Closest Approved Peer (d <= 0.15)", 160, 24);

            for (int i = 0; i < labels.length; i++) {
                double maxVal = Math.max(Math.max(userVals[i], peerVals[i]), 1.0);
                int uHeight = (int) ((userVals[i] / maxVal) * maxBarHeight);
                int pHeight = (int) ((peerVals[i] / maxVal) * maxBarHeight);

                int centerX = i * groupWidth + groupWidth / 2;

                g2.setColor(new Color(45, 125, 210));
                g2.fillRect(centerX - 38, baseLine - uHeight, 34, uHeight);
                g2.setColor(Color.DARK_GRAY);
                g2.drawString(String.format("%.0f", userVals[i]), centerX - 36, baseLine - uHeight - 4);

                g2.setColor(new Color(50, 168, 82));
                g2.fillRect(centerX + 4, baseLine - pHeight, 34, pHeight);
                g2.drawString(String.format("%.0f", peerVals[i]), centerX + 6, baseLine - pHeight - 4);

                g2.setColor(Color.BLACK);
                g2.drawString(labels[i], centerX - 48, baseLine + 18);
            }
        }
    }
}