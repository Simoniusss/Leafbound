package io.github.simoniusss.leafbound;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Base64;

import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class Vault {
    private static final String KEY = "leafbound.session";

    private static KeyStore keys() throws Exception {
        KeyStore keys = KeyStore.getInstance("AndroidKeyStore");
        keys.load(null);
        return keys;
    }

    static void clear() throws Exception {
        keys().deleteEntry(KEY);
    }

    static String seal(JSONObject data, String owner) throws Exception {
        SecretKey key = (SecretKey) keys().getKey(KEY, null);
        if (key == null) {
            KeyGenerator gen = KeyGenerator.getInstance("AES", "AndroidKeyStore");
            gen.init(
                    new KeyGenParameterSpec.Builder(
                                    KEY,
                                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .build());
            key = gen.generateKey();
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        cipher.updateAAD(owner.getBytes(StandardCharsets.UTF_8));
        JSONObject tokens =
                new JSONObject()
                        .put("accessToken", data.getString("accessToken"))
                        .put("refreshToken", data.getString("refreshToken"));
        return Base64.getEncoder().encodeToString(cipher.getIV())
                + "."
                + Base64.getEncoder()
                        .encodeToString(
                                cipher.doFinal(tokens.toString().getBytes(StandardCharsets.UTF_8)));
    }

    static JSONObject open(String value, String owner) throws Exception {
        String[] parts = value.split("[.]");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
                Cipher.DECRYPT_MODE,
                keys().getKey(KEY, null),
                new GCMParameterSpec(128, Base64.getDecoder().decode(parts[0])));
        cipher.updateAAD(owner.getBytes(StandardCharsets.UTF_8));
        return new JSONObject(
                new String(
                        cipher.doFinal(Base64.getDecoder().decode(parts[1])),
                        StandardCharsets.UTF_8));
    }
}
