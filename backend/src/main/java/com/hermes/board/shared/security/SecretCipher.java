package com.hermes.board.shared.security;

import com.hermes.board.auth.config.AuthProperties;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class SecretCipher {

  private static final String PREFIX = "enc::";
  private final SecretKeySpec secretKeySpec;
  private final SecureRandom secureRandom = new SecureRandom();

  public SecretCipher(AuthProperties authProperties) {
    this.secretKeySpec = new SecretKeySpec(sha256(authProperties.encryptionSecret()), "AES");
  }

  public String encrypt(String rawValue) {
    if (rawValue == null || rawValue.isBlank()) {
      return rawValue;
    }

    try {
      byte[] iv = new byte[12];
      secureRandom.nextBytes(iv);

      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, secretKeySpec, new GCMParameterSpec(128, iv));
      byte[] encrypted = cipher.doFinal(rawValue.getBytes(StandardCharsets.UTF_8));

      ByteBuffer buffer = ByteBuffer.allocate(iv.length + encrypted.length);
      buffer.put(iv);
      buffer.put(encrypted);
      return PREFIX + Base64.getEncoder().encodeToString(buffer.array());
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("Failed to encrypt secret", exception);
    }
  }

  public String decrypt(String storedValue) {
    if (storedValue == null || storedValue.isBlank() || !storedValue.startsWith(PREFIX)) {
      return storedValue;
    }

    try {
      byte[] payload = Base64.getDecoder().decode(storedValue.substring(PREFIX.length()));
      ByteBuffer buffer = ByteBuffer.wrap(payload);
      byte[] iv = new byte[12];
      buffer.get(iv);
      byte[] encrypted = new byte[buffer.remaining()];
      buffer.get(encrypted);

      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, secretKeySpec, new GCMParameterSpec(128, iv));
      return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("Failed to decrypt secret", exception);
    }
  }

  public String mask(String storedValue) {
    String raw = decrypt(storedValue);
    if (raw == null || raw.isBlank()) {
      return "";
    }
    String suffix = raw.length() <= 4 ? raw : raw.substring(raw.length() - 4);
    return "****" + suffix;
  }

  private byte[] sha256(String value) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 unavailable", exception);
    }
  }
}
