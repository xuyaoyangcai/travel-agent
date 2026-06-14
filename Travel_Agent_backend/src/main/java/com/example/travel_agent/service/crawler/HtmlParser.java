package com.example.travel_agent.service.crawler;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

@Component
public class HtmlParser {

    public String extractTitle(Document doc) {
        String title = doc.title();
        if (title != null && !title.isEmpty()) {
            title = title.replace("_百度百科", "").replace("_Wikipedia", "").trim();
            if (title.length() > 200) title = title.substring(0, 200);
        }
        return (title == null || title.isEmpty()) ? "未命名" : title;
    }

    public String extractContent(Document doc) {
        doc.select("script, style, nav, footer, header, .nav, .footer, .header, " +
                ".sidebar, .side-bar, .breadcrumb, .reference, .references, " +
                ".catlinks, .mw-jump, .hatnote, .noprint, .metadata").remove();

        Elements contentEls = doc.select(".lemma-content, .main-content, [class*=para], " +
                ".J-lemma-content, .lemma-container, #content, article, .content, " +
                ".entry-content, .mw-parser-output, .wiki-content, main, .article-content");

        if (!contentEls.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (Element el : contentEls) {
                String text = el.text().trim();
                if (!text.isEmpty()) {
                    sb.append(text).append("\n\n");
                }
            }
            return sb.toString().trim();
        }

        Element body = doc.body();
        return body != null ? body.text().trim() : "";
    }
}
