package uz.yes.grafana_sound;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import java.io.File;
import java.util.concurrent.CompletableFuture;
import java.util.ArrayList;
import java.util.List;

@RestController
@SpringBootApplication
public class GrafanaSoundAlert {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final String SOUND_FILE_PATH = "C:\\Users\\Admin\\grafana-sound\\src\\main\\resources\\alert.wav";

    @PostMapping("/alert")
    public ResponseEntity<String> handleAlert(@RequestBody String alertPayload) {
        try {
            System.out.println("Alert received: " + alertPayload);

            // Parse JSON to check alert status
            JsonNode alertJson = objectMapper.readTree(alertPayload);
            String mainStatus = alertJson.path("status").asText();

            // Only play sound for firing alerts
            if ("firing".equals(mainStatus)) {
                List<String> firingAlerts = getFiringAlertNames(alertJson);
                if (!firingAlerts.isEmpty()) {
                    System.out.println("🚨 FIRING ALERTS: " + firingAlerts);
                    playAlertSoundAsync();
                    return ResponseEntity.ok("Firing alerts processed with sound: " + firingAlerts.size() + " alerts");
                }
            } else if ("resolved".equals(mainStatus)) {
                List<String> resolvedAlerts = getResolvedAlertNames(alertJson);
                System.out.println("✅ RESOLVED ALERTS (no sound): " + resolvedAlerts);
                return ResponseEntity.ok("Resolved alerts - no sound played: " + resolvedAlerts.size() + " alerts");
            } else {
                // Check individual alert statuses in case of mixed states
                List<String> firingAlerts = checkIndividualFiringAlerts(alertJson);
                if (!firingAlerts.isEmpty()) {
                    System.out.println("🚨 INDIVIDUAL FIRING ALERTS: " + firingAlerts);
                    playAlertSoundAsync();
                    return ResponseEntity.ok("Individual firing alerts found: " + firingAlerts);
                }
            }

            return ResponseEntity.ok("No firing alerts - no sound played");

        } catch (Exception e) {
            System.err.println("Error processing alert: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(500).body("Error processing alert: " + e.getMessage());
        }
    }

    private List<String> getFiringAlertNames(JsonNode alertJson) {
        List<String> firingAlerts = new ArrayList<>();
        JsonNode alerts = alertJson.path("alerts");

        for (JsonNode alert : alerts) {
            String status = alert.path("status").asText();
            if ("firing".equals(status)) {
                String alertName = alert.path("labels").path("alertname").asText();
                String service = alert.path("labels").path("service").asText();
                String alertInfo = alertName + (service.isEmpty() ? "" : " (" + service + ")");
                firingAlerts.add(alertInfo);
            }
        }

        return firingAlerts;
    }

    private List<String> getResolvedAlertNames(JsonNode alertJson) {
        List<String> resolvedAlerts = new ArrayList<>();
        JsonNode alerts = alertJson.path("alerts");

        for (JsonNode alert : alerts) {
            String status = alert.path("status").asText();
            if ("resolved".equals(status)) {
                String alertName = alert.path("labels").path("alertname").asText();
                String service = alert.path("labels").path("service").asText();
                String alertInfo = alertName + (service.isEmpty() ? "" : " (" + service + ")");
                resolvedAlerts.add(alertInfo);
            }
        }

        return resolvedAlerts;
    }

    private List<String> checkIndividualFiringAlerts(JsonNode alertJson) {
        List<String> firingAlerts = new ArrayList<>();
        JsonNode alerts = alertJson.path("alerts");

        for (JsonNode alert : alerts) {
            String status = alert.path("status").asText();
            if ("firing".equals(status)) {
                String alertName = alert.path("labels").path("alertname").asText();
                firingAlerts.add(alertName);
            }
        }

        return firingAlerts;
    }

    private void playAlertSoundAsync() {
        // Play sound asynchronously to avoid blocking HTTP response
        CompletableFuture.runAsync(this::playAlertSound);
    }

    private void playAlertSound() {
        try {
            File soundFile = new File(SOUND_FILE_PATH);

            if (!soundFile.exists()) {
                System.err.println("❌ Sound file not found: " + SOUND_FILE_PATH);
                // Fallback: system beep
                java.awt.Toolkit.getDefaultToolkit().beep();
                return;
            }

            AudioInputStream audioIn = AudioSystem.getAudioInputStream(soundFile);
            Clip clip = AudioSystem.getClip();
            clip.open(audioIn);

            // Add listener to clean up resources when sound finishes
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    clip.close();
                    try {
                        audioIn.close();
                    } catch (Exception e) {
                        // Ignore cleanup errors
                    }
                }
            });

            clip.start();
            System.out.println("🔊 Playing alert sound: " + soundFile.getName());

        } catch (Exception e) {
            System.err.println("❌ Error playing sound: " + e.getMessage());
            e.printStackTrace();
            // Fallback: system beep
            try {
                java.awt.Toolkit.getDefaultToolkit().beep();
                System.out.println("🔔 Played system beep as fallback");
            } catch (Exception ignored) {
                System.err.println("❌ Even system beep failed");
            }
        }
    }
    public static void main(String[] args) {
        SpringApplication.run(GrafanaSoundAlert.class, args);
        System.out.println("🚀 Grafana Sound Alert Webhook running on port 8080");
        System.out.println("🔥 Only 'firing' status alerts will trigger sounds");
        System.out.println("✅ 'resolved' alerts will be silent");
    }
}