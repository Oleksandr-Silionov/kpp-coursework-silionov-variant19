package ua.edu.nupp.kpp.server;

public final class WorkRequestLifecycle {

    private WorkRequestLifecycle() {
    }

    public static boolean canTransition(String from, String to) {
        if (from == null || to == null) {
            return false;
        }

        return switch (from) {
            case "CREATED" -> "VERIFIED".equals(to);
            case "VERIFIED" -> "PLANNED".equals(to);
            case "PLANNED" -> "COMPLETED".equals(to);
            default -> false;
        };
    }
}