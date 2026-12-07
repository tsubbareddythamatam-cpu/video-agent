package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * AGENT — A/B TEST PREP (Phase 3)
 * At the metadata stage, generates 3 extra title variants and 3 thumbnail
 * text variants for the job, so the owner can test which wording pulls
 * more clicks. Variants live on the job (titleVariants /
 * thumbnailTextVariants); the winner is recorded later via
 * POST /api/pipeline/{id}/ab-winner.
 *
 * Generation is best-effort: PipelineService calls this inside a guard, so
 * a provider hiccup here never blocks the approval gate.
 */
@Service
public class ABTestAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(ABTestAgent.class);

    private final ProviderManagerService providers;

    public ABTestAgent(ProviderManagerService providers) {
        this.providers = providers;
    }

    @Override
    public String name() { return "ABTestAgent"; }

    /** Fills job.titleVariants (3) and job.thumbnailTextVariants (3). */
    public void generateVariants(VideoJob job) {
        if (job.getTitle() == null || job.getTitle().isBlank()) return;

        String titles = providers.chat("""
                You write alternative titles for a Telugu devotional YouTube Short.
                Reply with EXACTLY 3 lines, one title per line, no numbering, no quotes.
                Each title: mix of English + Telugu script, one emoji, ends with #shorts.
                Make the 3 genuinely different angles: (1) curiosity question,
                (2) emotional/devotional, (3) power/shock reveal. Same facts as the
                original — describe only what is in the video.
                """,
                "Original title: " + job.getTitle() + "\nScript:\n" + job.getScript());
        job.setTitleVariants(firstLines(titles, 3));

        String thumbs = providers.chat("""
                You write thumbnail text for a Telugu devotional YouTube Short.
                Reply with EXACTLY 3 lines, one text per line, no numbering, no quotes.
                Each text: MAX 4 words, big readable words, Telugu script or simple
                English, high emotion (wonder, power, devotion). No complete sentences.
                """,
                "Title: " + job.getTitle() + "\nScript:\n" + job.getScript());
        job.setThumbnailTextVariants(firstLines(thumbs, 3));

        log.info("A/B variants ready for '{}': titles={}, thumbs={}",
                job.getTopic(), job.getTitleVariants().size(), job.getThumbnailTextVariants().size());
    }

    @Override
    public void run(VideoJob job) {
        generateVariants(job);
    }

    private List<String> firstLines(String text, int max) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String line : text.split("\\R")) {
            String clean = line.strip().replaceFirst("^[0-9]+[.)]\\s*", "");
            if (!clean.isBlank()) out.add(clean);
            if (out.size() == max) break;
        }
        return out;
    }
}
