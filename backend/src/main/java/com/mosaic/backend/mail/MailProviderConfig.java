package com.mosaic.backend.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Locally nothing changes (Gmail through spring.mail.*).
 * With mosaic.mail.provider=brevo, all mail goes through Brevo's web API instead.
 */
@Configuration
public class MailProviderConfig {

    @Bean
    @ConditionalOnProperty(name = "mosaic.mail.provider", havingValue = "brevo")
    public JavaMailSender brevoMailSender(@Value("${mosaic.mail.brevo-api-key:}") String apiKey,
                                          @Value("${mosaic.mail.banner-url:}") String bannerUrl) {
        if (apiKey.isBlank()) {
            throw new IllegalStateException("mosaic.mail.provider is brevo but mosaic.mail.brevo-api-key is empty");
        }
        return new BrevoMailSender(apiKey, bannerUrl);
    }
}