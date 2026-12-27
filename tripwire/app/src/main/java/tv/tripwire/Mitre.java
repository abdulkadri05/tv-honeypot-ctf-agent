package tv.tripwire;

final class Mitre {
    private Mitre() {}

    static final String[] SCAN = {"T1046", "Network Service Discovery"};
    static final String[] BRUTE = {"T1110", "Brute Force"};
    static final String[] REMOTE = {"T1021", "Remote Services"};
    static final String[] WEB = {"T1190", "Exploit Public-Facing Application"};
    static final String[] RECON = {"T1595", "Active Scanning"};
    static final String[] DEFAULT_CREDS = {"T1078", "Valid Accounts"};
}
