package com.example.travel_agent.service.crawler;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class ContentChunker {

    private static final int MAX_CHUNK_CHARS = 2000;

    public List<String> chunk(String text) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) return chunks;

        String[] paragraphs = text.split("\\n\\s*\\n");
        StringBuilder current = new StringBuilder();

        for (String para : paragraphs) {
            String trimmed = para.trim();
            if (trimmed.isEmpty()) continue;

            if (current.length() + trimmed.length() + 2 <= MAX_CHUNK_CHARS) {
                if (current.length() > 0) current.append("\n\n");
                current.append(trimmed);
            } else {
                if (current.length() > 0) {
                    chunks.add(current.toString());
                    current = new StringBuilder();
                }
                if (trimmed.length() > MAX_CHUNK_CHARS) {
                    splitLongText(trimmed, chunks);
                } else {
                    current.append(trimmed);
                }
            }
        }
        if (current.length() > 0) {
            chunks.add(current.toString());
        }
        return chunks;
    }

    private void splitLongText(String text, List<String> chunks) {
        String[] sentences = text.split("(?<=[。！？\\.\\!\\?])");
        StringBuilder buf = new StringBuilder();
        for (String sent : sentences) {
            if (buf.length() + sent.length() > MAX_CHUNK_CHARS) {
                if (buf.length() > 0) {
                    chunks.add(buf.toString());
                    buf = new StringBuilder();
                }
                if (sent.length() > MAX_CHUNK_CHARS) {
                    sent = sent.substring(0, MAX_CHUNK_CHARS);
                }
            }
            buf.append(sent);
        }
        if (buf.length() > 0) chunks.add(buf.toString());
    }
}
