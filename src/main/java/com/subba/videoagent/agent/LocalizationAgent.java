package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * AGENT — LOCALIZATION (Phase 3)
 * Translates a job's finished metadata (title, description, tags) into
 * Hindi and English variants, stored on the job as
 * localizedTitles / localizedDescriptions / localizedTags keyed by
 * language name ("Hindi", "English"). The original metadata is Telugu +
 * English mixed for the home audience; these variants serve the
 * Hindi-belt and global uploads of the same Short.
 *
 * Triggered on demand: POST /api/pipeline/{id}/localize.
 */
@Service
public class LocalizationAgent implements Agent {

    /** Languages every localize() call produces. */
    public static final List<String> LANGUAGES = List.of("Hindi", "English");

    private final ProviderManagerService providers;

    public LocalizationAgent(ProviderManagerService providers) {
        this.providers = providers;
    }

    @Override
    public String name() { return "LocalizationAgent"; }

    /** Fills the job's localized* maps for LANGUAGES. Needs title/description/tags set. */
    public void localize(VideoJob job) {
        if (job.getTitle() == null || job.getTitle().isBlank()) {
            throw new IllegalStateException("Job has no metadata yet — localize after the METADATA stage.");
        }
        for (String lang : LANGUAGES) {
            String out = providers.chat("""
                    You localize YouTube Shorts metadata. Translate faithfully into the
                    target language, keeping the devotional tone, the emoji and #shorts.
                    Reply in EXACTLY this format, nothing else:
                    TITLE: <translated title, one line>
                    DESCRIPTION: <translated description>
                    TAGS: <translated tags, comma separated, no # symbol>
                    For Hindi use Devanagari script. For English use plain English
                    (translate the Telugu parts too). Keep deity names correct.
                    """,
                    "Target language: " + lang
                    + "\n\nTITLE: " + job.getTitle()
                    + "\nDESCRIPTION: " + job.getDescription()
                    + "\nTAGS: " + job.getTags());
            for (String line : out.split("\\R")) {
                if (line.startsWith("TITLE:")) job.getLocalizedTitles().put(lang, line.substring(6).strip());
                else if (line.startsWith("DESCRIPTION:")) job.getLocalizedDescriptions().put(lang, line.substring(12).strip());
                else if (line.startsWith("TAGS:")) job.getLocalizedTags().put(lang, line.substring(5).strip());
            }
        }
    }

    @Override
    public void run(VideoJob job) {
        localize(job);
    }
}
