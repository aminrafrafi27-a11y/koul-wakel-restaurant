package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

/** Stockage des images téléversées sur le disque (servies sous /uploads/**, voir WebConfig). */
@Slf4j
@Service
public class FileStorageService {

    private static final Map<String, String> ALLOWED_TYPES = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp");

    private final Path rootDir;

    public FileStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.rootDir = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    /**
     * Enregistre une image dans le sous-dossier donné et renvoie son URL publique.
     * Le nom du fichier est généré (UUID) : aucun nom fourni par l'utilisateur n'est utilisé sur le disque.
     */
    public String storeImage(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Aucun fichier reçu.");
        }
        String extension = ALLOWED_TYPES.get(file.getContentType());
        if (extension == null) {
            throw new BusinessException("Format d'image non supporté : utilisez JPEG, PNG ou WebP.");
        }
        try {
            Path dir = rootDir.resolve(folder).normalize();
            Files.createDirectories(dir);
            String filename = UUID.randomUUID() + extension;
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            }
            return "/uploads/" + folder + "/" + filename;
        } catch (IOException e) {
            throw new IllegalStateException("Impossible d'enregistrer l'image", e);
        }
    }

    /** Supprime une image précédemment téléversée (ignore les images fournies avec l'application). */
    public void deleteIfUploaded(String publicUrl) {
        if (publicUrl == null || !publicUrl.startsWith("/uploads/")) {
            return;
        }
        Path file = rootDir.resolve(publicUrl.substring("/uploads/".length())).normalize();
        if (!file.startsWith(rootDir)) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Impossible de supprimer l'ancienne image {}", file, e);
        }
    }
}
