package com.punnyai.jewelers.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String env = "development";
    private String baseUrl = "http://localhost:8080";
    private String frontendUrl = "http://localhost:5173";
    private String corsAllowedOrigins = "http://localhost:5173";
    private String uploadDir = "../uploads";
    private boolean seedDemoData = true;
    private int reservationMinutes = 20;

    private Jwt jwt = new Jwt();
    private Demo demo = new Demo();
    private Razorpay razorpay = new Razorpay();
    private Shiprocket shiprocket = new Shiprocket();
    private Cloudinary cloudinary = new Cloudinary();
    private Smtp smtp = new Smtp();
    private Whatsapp whatsapp = new Whatsapp();

    @Data
    public static class Jwt {
        private String secret;
        private long accessExpMinutes = 60;
        private long refreshExpDays = 7;
    }

    @Data
    public static class Demo {
        private String adminEmail;
        private String adminPassword;
        private String staffEmail;
        private String staffPassword;
        private String customerEmail;
        private String customerPassword;
        private String wholesaleEmail;
        private String wholesalePassword;
    }

    @Data
    public static class Razorpay {
        private String mode = "simulated";
        private String keyId = "";
        private String keySecret = "";
        private String webhookSecret = "";

        public boolean isLiveConfigured() {
            return !"simulated".equalsIgnoreCase(mode)
                    && keyId != null && !keyId.isBlank()
                    && keySecret != null && !keySecret.isBlank();
        }
    }

    @Data
    public static class Shiprocket {
        private String mode = "simulated";
        private String email = "";
        private String password = "";
        private String pickupLocation = "Primary";
        private String webhookToken = "";

        public boolean isLiveConfigured() {
            return !"simulated".equalsIgnoreCase(mode)
                    && email != null && !email.isBlank()
                    && password != null && !password.isBlank();
        }
    }

    @Data
    public static class Cloudinary {
        private String cloudName = "";
        private String apiKey = "";
        private String apiSecret = "";
    }

    @Data
    public static class Smtp {
        private String fromEmail = "no-reply@punnyai.local";
        private String fromName = "PUNNYAI JEWELERS";
    }

    @Data
    public static class Whatsapp {
        private String apiVersion = "v21.0";
        private String phoneNumberId = "";
        private String accessToken = "";

        public boolean isLiveConfigured() {
            return phoneNumberId != null && !phoneNumberId.isBlank()
                    && accessToken != null && !accessToken.isBlank();
        }
    }
}
