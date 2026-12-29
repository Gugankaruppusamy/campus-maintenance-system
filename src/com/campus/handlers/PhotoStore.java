package com.campus.handlers;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.UUID;

/**
 * Saves a data-URL (e.g. "data:image/jpeg;base64,....") sent from the browser
 * to the uploads/ folder and returns the generated filename.
 *
 * The frontend reads the chosen file with FileReader.readAsDataURL and sends
 * it as a JSON string field. This sidesteps writing a multipart/form-data
 * parser for what is otherwise a dependency-free project.
 */
public class PhotoStore {

    private static final Path UPLOAD_DIR = Paths.get(System.getProperty("uploads.dir", "uploads"));

    static {
        try { Files.createDirectories(UPLOAD_DIR); } catch (IOException ignored) { }
    }

    public static String save(String dataUrl) throws IOException {
        String mime = "image/jpeg";
        String base64 = dataUrl;
        int commaIdx = dataUrl.indexOf(',');
        if (dataUrl.startsWith("data:") && commaIdx > -1) {
            String header = dataUrl.substring(5, commaIdx); // e.g. image/png;base64
            mime = header.split(";")[0];
            base64 = dataUrl.substring(commaIdx + 1);
        }
        String ext = mime.contains("png") ? "png" : mime.contains("gif") ? "gif" : mime.contains("webp") ? "webp" : "jpg";
        String filename = UUID.randomUUID().toString() + "." + ext;
        byte[] bytes = Base64.getDecoder().decode(base64);
        try (FileOutputStream fos = new FileOutputStream(UPLOAD_DIR.resolve(filename).toFile())) {
            fos.write(bytes);
        }
        return filename;
    }
}
