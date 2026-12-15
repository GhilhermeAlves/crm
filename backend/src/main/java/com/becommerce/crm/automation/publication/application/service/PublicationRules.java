package com.becommerce.crm.automation.publication.application.service;

import com.becommerce.crm.automation.publication.domain.Publication;
import com.becommerce.crm.automation.publication.domain.PublicationMedia;
import com.becommerce.crm.automation.publication.domain.PublicationType;
import com.becommerce.crm.automation.publication.domain.exception.PublicationValidationException;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class PublicationRules {
    static final long IMAGE_MAX = 8L * 1024L * 1024L;
    static final long VIDEO_MAX = 300L * 1024L * 1024L;
    static final int POST_CAPTION_MAX = 2200;
    static final int REELS_CAPTION_MAX = 2200;
    static final int REELS_MIN_SECONDS = 3;
    static final int REELS_MAX_SECONDS = 15 * 60;
    static final int STORY_MAX_SECONDS = 60;
    private static final Set<String> IMG = Set.of("image/jpeg", "image/png");
    private static final Set<String> VID = Set.of("video/mp4", "video/quicktime");

    private PublicationRules() {}

    static void validate(Publication publication, List<PublicationMedia> media) {
        PublicationType type = publication.getType();
        if (type == null) throw new PublicationValidationException("Tipo da publicação é obrigatório.");
        if (media == null || media.isEmpty()) throw new PublicationValidationException("Adicione ao menos uma mídia.");
        String caption = publication.getCaption() == null ? "" : publication.getCaption();

        switch (type) {
            case POST -> validatePost(media, caption);
            case REELS -> validateReels(media, caption);
            case STORIES -> validateStories(media, caption);
        }
    }

    private static void validatePost(List<PublicationMedia> media, String caption) {
        if (caption.length() > POST_CAPTION_MAX) throw new PublicationValidationException("Legenda do Post deve ter no máximo 2.200 caracteres.");
        boolean allImages = media.stream().allMatch(m -> isImage(m.getMimeType()));
        boolean singleVideo = media.size() == 1 && isVideo(media.get(0).getMimeType());
        if (!allImages && !singleVideo) {
            throw new PublicationValidationException("Post aceita até 10 imagens JPEG/PNG ou 1 vídeo MP4/MOV.");
        }
        if (allImages) {
            if (media.size() > 10) throw new PublicationValidationException("Post aceita no máximo 10 imagens.");
            for (PublicationMedia m : media) {
                requireImage(m);
                if (m.getSizeBytes() > IMAGE_MAX) throw new PublicationValidationException("Cada imagem do Post deve ter no máximo 8 MB.");
            }
        } else {
            PublicationMedia v = media.get(0);
            requireVideo(v);
            if (v.getSizeBytes() > VIDEO_MAX) throw new PublicationValidationException("Vídeo do Post deve ter no máximo 300 MB.");
        }
    }

    private static void validateReels(List<PublicationMedia> media, String caption) {
        if (caption.length() > REELS_CAPTION_MAX) throw new PublicationValidationException("Legenda do Reels deve ter no máximo 2.200 caracteres.");
        if (media.size() != 1) throw new PublicationValidationException("Reels aceita apenas 1 vídeo.");
        PublicationMedia v = media.get(0);
        requireVideo(v);
        if (v.getSizeBytes() > VIDEO_MAX) throw new PublicationValidationException("Vídeo do Reels deve ter no máximo 300 MB.");
        Integer d = v.getDurationSeconds();
        if (d == null || d < REELS_MIN_SECONDS || d > REELS_MAX_SECONDS) {
            throw new PublicationValidationException("Reels deve ter duração entre 3 segundos e 15 minutos.");
        }
        if (!isVertical916(v.getWidth(), v.getHeight())) {
            throw new PublicationValidationException("Reels exige vídeo vertical no formato 9:16.");
        }
    }

    private static void validateStories(List<PublicationMedia> media, String caption) {
        if (caption != null && !caption.isBlank()) throw new PublicationValidationException("Stories não aceita legenda.");
        if (media.size() != 1) throw new PublicationValidationException("Stories aceita apenas 1 mídia.");
        PublicationMedia m = media.get(0);
        if (isImage(m.getMimeType())) {
            if (m.getSizeBytes() > IMAGE_MAX) throw new PublicationValidationException("Imagem do Stories deve ter no máximo 8 MB.");
            return;
        }
        if (isVideo(m.getMimeType())) {
            if (m.getSizeBytes() > VIDEO_MAX) throw new PublicationValidationException("Vídeo do Stories deve ter no máximo 300 MB.");
            Integer d = m.getDurationSeconds();
            if (d == null || d <= 0 || d > STORY_MAX_SECONDS) {
                throw new PublicationValidationException("Vídeo do Stories deve ter até 60 segundos.");
            }
            return;
        }
        throw new PublicationValidationException("Stories aceita imagem JPEG/PNG ou vídeo MP4/MOV.");
    }

    private static void requireImage(PublicationMedia m) {
        if (!isImage(m.getMimeType())) throw new PublicationValidationException("Formato de imagem inválido. Use JPEG ou PNG.");
    }
    private static void requireVideo(PublicationMedia m) {
        if (!isVideo(m.getMimeType())) throw new PublicationValidationException("Formato de vídeo inválido. Use MP4 ou MOV.");
    }
    private static boolean isImage(String mime) { return mime != null && IMG.contains(mime.toLowerCase(Locale.ROOT)); }
    private static boolean isVideo(String mime) { return mime != null && VID.contains(mime.toLowerCase(Locale.ROOT)); }

    static boolean isVertical916(Integer width, Integer height) {
        if (width == null || height == null || width <= 0 || height <= 0) return false;
        double ratio = (double) width / (double) height;
        double target = 9.0 / 16.0; // 0.5625
        return Math.abs(ratio - target) <= 0.03;
    }
}
