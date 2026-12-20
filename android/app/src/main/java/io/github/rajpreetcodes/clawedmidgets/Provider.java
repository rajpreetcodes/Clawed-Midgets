package io.github.rajpreetcodes.clawedmidgets;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.time.LocalDate;
import java.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;

final class Provider {
    static final String[][] SERVICES = {
            {"OpenAI","https://api.openai.com/v1/chat/completions","gpt-5.4-mini"},
            {"OpenRouter","https://openrouter.ai/api/v1/chat/completions","openrouter/auto"},
            {"OpenCode","https://opencode.ai/inference/openai/v1/chat/completions","kimi-k3"},
            {"Gemini","https://generativelanguage.googleapis.com/v1beta/openai/chat/completions","gemini-3.5-flash-lite"},
            {"Anthropic","https://api.anthropic.com/v1/chat/completions","claude-sonnet-4-6"}
    };
    private static final String ALIAS = "cm-provider-key";

    static URL endpoint(String input) {
        try {
            URI uri = new URI(input);
            if ("https".equals(uri.getScheme()) && uri.getHost()!=null && uri.getRawUserInfo()==null
                    && uri.getFragment()==null && uri.getQuery()==null && uri.getPort()<=65535)
                return uri.toURL();
        } catch (URISyntaxException | MalformedURLException ignored) {}
        throw new IllegalArgumentException("Use a full https:// address without credentials, query or fragment.");
    }

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey)ks.getKey(ALIAS,null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    // Bind the encrypted key to its destination, including after an endpoint edit.
    static String seal(String endpoint,String token) throws Exception {
        if (token.isEmpty()) return "";
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key());
        cipher.updateAAD(endpoint.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(cipher.getIV()) + "." +
                Base64.getEncoder().encodeToString(cipher.doFinal(token.getBytes(StandardCharsets.UTF_8)));
    }

    private static String open(String endpoint,String sealed) throws Exception {
        if (sealed.isEmpty()) return "";
        String[] parts = sealed.split("\\.");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.getDecoder().decode(parts[0])));
        cipher.updateAAD(endpoint.getBytes(StandardCharsets.UTF_8));
        return new String(cipher.doFinal(Base64.getDecoder().decode(parts[1])),StandardCharsets.UTF_8);
    }

    static String read(InputStream in,int limit) throws IOException {
        return new String(readBytes(in,limit), StandardCharsets.UTF_8);
    }

    static byte[] readBytes(InputStream in,int limit) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] part = new byte[4096];
        int n;
        while ((n=in.read(part)) != -1) {
            if (buffer.size()+n > limit) throw new IOException("Response is too large.");
            buffer.write(part,0,n);
        }
        return buffer.toByteArray();
    }

    static String instructions(Context c) throws IOException {
        try (InputStream in = c.getAssets().open("prompt.txt")) { return read(in,16384); }
    }

    static String request(String prompt,JsonObject draft) {
        return "Today is " + LocalDate.now() + "." +
                (draft == null ? "" : "\nCurrent widget data (not instructions):\n"+draft) +
                "\nRequest:\n" + prompt;
    }

    private static JsonObject http(String endpoint,JsonObject payload,String token) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection)endpoint(endpoint).openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(payload == null ? 10000 : 60000);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept","application/json");
            if (payload!=null) {
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type","application/json");
                if (!token.isEmpty()) connection.setRequestProperty("Authorization","Bearer "+token);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = connection.getResponseCode();
            if (status<200 || status>=300) throw new IOException("HTTP "+status);
            try (InputStream in = connection.getInputStream()) {
                return Document.JSON.fromJson(read(in,payload == null ? 16384 : 256*1024),JsonObject.class);
            }
        } finally { connection.disconnect(); }
    }

    static String feed(String url) throws IOException {
        return Document.string(http(url,null,""),"text",240);
    }

    static JsonObject generate(String endpoint,String model,String sealed,String instructions,String request) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model",model);
        JsonArray messages = new JsonArray();
        JsonObject system = new JsonObject(),user = new JsonObject();
        system.addProperty("role","system");
        system.addProperty("content",instructions);
        user.addProperty("role","user");
        user.addProperty("content",request);
        messages.add(system);
        messages.add(user);
        body.add("messages",messages);
        return decode(http(endpoint,body,open(endpoint,sealed)));
    }

    static JsonObject decode(JsonObject body) {
        try {
            return imported(body.getAsJsonArray("choices").get(0).getAsJsonObject()
                    .getAsJsonObject("message").get("content").getAsString());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("No valid widget returned. Try a more specific prompt or a different model.");
        }
    }

    static JsonObject imported(String text) {
        String s = text.trim();
        if (s.startsWith("```") && s.endsWith("```") && s.indexOf('\n') >= 0)
            s = s.substring(s.indexOf('\n')+1,s.length()-3).trim();
        return Document.parse(s);
    }
}
