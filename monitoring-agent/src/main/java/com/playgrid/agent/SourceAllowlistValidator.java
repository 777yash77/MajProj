package com.playgrid.agent;

import java.net.URI;
import java.util.List;
import java.util.Set;

/**
 * Strict SSRF & scheme allowlist validator for owner-configured camera sources.
 * Never scans networks, never attempts default credentials, and never allows arbitrary URL fetching.
 */
public final class SourceAllowlistValidator {
    private static final Set<String> ALLOWED_SCHEMES = Set.of("rtsp", "rtsps", "file");

    private SourceAllowlistValidator() {}

    public static void validate(String rawUri, Set<String> allowedHosts) {
        if (rawUri == null || rawUri.isBlank()) {
            throw new IllegalArgumentException("Camera source URI must not be blank");
        }
        URI uri = URI.create(rawUri.trim());
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (!ALLOWED_SCHEMES.contains(scheme)) {
            throw new IllegalArgumentException("Disallowed camera scheme: " + scheme + " (only rtsp, rtsps, file permitted)");
        }
        if ("file".equals(scheme)) {
            if (rawUri.contains("..")) {
                throw new IllegalArgumentException("Path traversal disallowed in file camera source");
            }
            return;
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("RTSP URI must include an explicit host");
        }
        if (allowedHosts == null || allowedHosts.isEmpty() || !allowedHosts.contains(host.toLowerCase())) {
            throw new IllegalArgumentException("RTSP host '" + host + "' is not in the deployment allowlist");
        }
    }

    public interface DetectorAdapter {
        String name();
        boolean available();
        String statusMessage();
        List<String> capabilities();
    }

    /**
     * Default truthful adapter when no validated licensed ONNX/action-recognition model is installed.
     * Deliberately refuses to claim motion detection recognizes fights or theft.
     */
    public static final class UnavailableDetectorAdapter implements DetectorAdapter {
        @Override public String name() { return "UNAVAILABLE_LOCAL_DETECTOR"; }
        @Override public boolean available() { return false; }
        @Override public String statusMessage() {
            return "DETECTOR_UNAVAILABLE: No validated licensed fight/action or object-removal model weights are bundled in MVP.";
        }
        @Override public List<String> capabilities() { return List.of(); }
    }
}
