import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AlternativeService {
    public static final double MAXIMUM_PROFILE_DISTANCE = 0.15;
    public static final int MAXIMUM_SIMILAR_APPLICANTS = 5;

    private final LoanDatabase database;

    public AlternativeService(LoanDatabase database) {
        if (database == null) {
            throw new IllegalArgumentException("LoanDatabase cannot be null.");
        }
        this.database = database;
    }

    public Map<String, Object> compareWithApprovedApplicant(ApplicantProfile profile, boolean predictedApproved) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("closestMatch", null);
        result.put("closestMatchDistance", null);
        result.put("suggestionStatus", predictedApproved ? "NO_CLOSE_MATCH" : "APPLICATION_NOT_APPROVED");
        result.put("suggestedLoanAmount", null);
        result.put("suggestedLoanTerm", null);

        if (profile == null || !database.isDataLoaded()) {
            return result;
        }

        List<Integer> approvedIndices = database.getApprovedRecordIndices();

        // FR2: Closest approved historical match across all 11 features (d <= 0.15)
        int bestMatchIndex = -1;
        double bestMatchDistance = Double.POSITIVE_INFINITY;
        for (int idx : approvedIndices) {
            double dist = calculateProfileDistance(profile, idx, false);
            if (dist <= MAXIMUM_PROFILE_DISTANCE && dist < bestMatchDistance) {
                bestMatchDistance = dist;
                bestMatchIndex = idx;
            }
        }
        if (bestMatchIndex != -1) {
            result.put("closestMatch", database.getHistoricalProfile(bestMatchIndex));
            result.put("closestMatchDistance", bestMatchDistance);
        }

        // FR3: Higher-loan suggestion only when current application is predicted approved
        if (!predictedApproved) {
            return result;
        }

        List<CandidatePeer> closePeers = new ArrayList<>();
        for (int idx : approvedIndices) {
            Set<String> filledFields = database.getFilledFieldNames(idx);
            if (filledFields.contains("LoanAmount") || filledFields.contains("Loan_Amount_Term")) {
                continue;
            }
            double dist = calculateProfileDistance(profile, idx, true);
            if (dist <= MAXIMUM_PROFILE_DISTANCE) {
                closePeers.add(new CandidatePeer(idx, dist, database.getHistoricalProfile(idx)));
            }
        }

        if (closePeers.isEmpty()) {
            result.put("suggestionStatus", "NO_CLOSE_MATCH");
            return result;
        }

        closePeers.sort(Comparator.comparingDouble(c -> c.distance));
        int limit = Math.min(MAXIMUM_SIMILAR_APPLICANTS, closePeers.size());
        List<CandidatePeer> topPeers = closePeers.subList(0, limit);

        double currentLoanAmount = (profile.getLoanAmount() == null) ? 0.0 : profile.getLoanAmount();
        CandidatePeer bestHigher = null;

        for (CandidatePeer peer : topPeers) {
            Double peerAmount = peer.profile.getLoanAmount();
            if (peerAmount != null && peerAmount > currentLoanAmount) {
                if (bestHigher == null
                        || peerAmount > bestHigher.profile.getLoanAmount()
                        || (Double.compare(peerAmount, bestHigher.profile.getLoanAmount()) == 0
                            && peer.distance < bestHigher.distance)) {
                    bestHigher = peer;
                }
            }
        }

        if (bestHigher != null) {
            result.put("suggestionStatus", "HIGHER_AMOUNT_FOUND");
            result.put("suggestedLoanAmount", bestHigher.profile.getLoanAmount());
            result.put("suggestedLoanTerm", bestHigher.profile.getLoanAmountTerm());
        } else {
            result.put("suggestionStatus", "NONE_HIGHER");
        }

        return result;
    }

    public double calculateProfileDistance(ApplicantProfile profile, int historicalRecordIndex,
                                           boolean excludeLoanAmount) {
        if (profile == null) {
            throw new IllegalArgumentException("ApplicantProfile cannot be null.");
        }
        ApplicantProfile historical = database.getHistoricalProfile(historicalRecordIndex);

        double totalDistance = 0.0;
        int featureCount = 0;

        totalDistance += categoricalDistance(profile.getGender(), historical.getGender());
        featureCount++;

        totalDistance += categoricalDistance(profile.getMarried(), historical.getMarried());
        featureCount++;

        totalDistance += categoricalDistance(
            normalizeDependents(profile.getDependents()),
            normalizeDependents(historical.getDependents()));
        featureCount++;

        totalDistance += categoricalDistance(profile.getEducation(), historical.getEducation());
        featureCount++;

        totalDistance += categoricalDistance(profile.getSelfEmployed(), historical.getSelfEmployed());
        featureCount++;

        totalDistance += numericPercentileDistance(
            "ApplicantIncome", profile.getApplicantIncome(), historical.getApplicantIncome());
        featureCount++;

        totalDistance += numericPercentileDistance(
            "CoapplicantIncome", profile.getCoApplicantIncome(), historical.getCoApplicantIncome());
        featureCount++;

        if (!excludeLoanAmount) {
            totalDistance += numericPercentileDistance(
                "LoanAmount", profile.getLoanAmount(), historical.getLoanAmount());
            featureCount++;
        }

        totalDistance += numericPercentileDistance(
            "Loan_Amount_Term",
            toDoubleOrNull(profile.getLoanAmountTerm()),
            toDoubleOrNull(historical.getLoanAmountTerm()));
        featureCount++;

        totalDistance += integerExactDistance(profile.getCreditHistory(), historical.getCreditHistory());
        featureCount++;

        totalDistance += categoricalDistance(profile.getPropertyArea(), historical.getPropertyArea());
        featureCount++;

        return totalDistance / featureCount;
    }

    private double numericPercentileDistance(String fieldName, Double a, Double b) {
        if (a == null && b == null) return 0.0;
        if (a == null || b == null) return 1.0;
        if (Double.compare(a, b) == 0) return 0.0;
        double rankA = database.getPercentileRank(fieldName, a);
        double rankB = database.getPercentileRank(fieldName, b);
        return Math.abs(rankA - rankB);
    }

    private static double categoricalDistance(String a, String b) {
        String normA = (a == null) ? "" : a.trim();
        String normB = (b == null) ? "" : b.trim();
        return normA.equalsIgnoreCase(normB) ? 0.0 : 1.0;
    }

    private static double integerExactDistance(Integer a, Integer b) {
        if (a == null && b == null) return 0.0;
        if (a == null || b == null) return 1.0;
        return a.equals(b) ? 0.0 : 1.0;
    }

    private static String normalizeDependents(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.equals("3+") ? "3" : trimmed;
    }

    private static Double toDoubleOrNull(Integer value) {
        return (value == null) ? null : value.doubleValue();
    }

    private static class CandidatePeer {
        final int recordIndex;
        final double distance;
        final ApplicantProfile profile;

        CandidatePeer(int recordIndex, double distance, ApplicantProfile profile) {
            this.recordIndex = recordIndex;
            this.distance = distance;
            this.profile = profile;
        }
    }
}
