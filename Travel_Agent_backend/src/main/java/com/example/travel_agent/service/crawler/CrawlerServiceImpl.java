package com.example.travel_agent.service.crawler;

import com.example.travel_agent.po.ExternalSourceConfig;
import com.example.travel_agent.po.KnowledgeItem;
import com.example.travel_agent.repository.KnowledgeItemRepository;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
public class CrawlerServiceImpl implements CrawlerService {

    private final HtmlParser htmlParser;
    private final ContentChunker contentChunker;
    private final KnowledgeItemRepository knowledgeItemRepository;

    @Autowired
    public CrawlerServiceImpl(HtmlParser htmlParser, ContentChunker contentChunker,
                              KnowledgeItemRepository knowledgeItemRepository) {
        this.htmlParser = htmlParser;
        this.contentChunker = contentChunker;
        this.knowledgeItemRepository = knowledgeItemRepository;
    }

    @Override
    @Transactional
    public int crawl(ExternalSourceConfig config) {
        int savedCount = 0;
        String baseUrl = config.getBaseUrl();
        if (baseUrl == null || baseUrl.trim().isEmpty()) return 0;

        try {
            Document doc = fetchWithRetry(baseUrl, 2);
            if (doc == null) return 0;

            String title = htmlParser.extractTitle(doc);
            String content = htmlParser.extractContent(doc);
            List<String> chunks = contentChunker.chunk(content);

            if (chunks.isEmpty() && !content.isEmpty()) {
                chunks.add(content);
            }

            List<KnowledgeItem> existingItems = knowledgeItemRepository.findByUserIdAndSourceUrl(0, baseUrl);
            if (!existingItems.isEmpty()) {
                KnowledgeItem existing = existingItems.get(0);
                existing.setContent(content);
                existing.setTitle(title);
                existing.setSourceTitle(title);
                existing.setUpdatedAt(new Date());
                knowledgeItemRepository.save(existing);
                savedCount = 1;
            } else {
                for (int i = 0; i < chunks.size(); i++) {
                    KnowledgeItem item = new KnowledgeItem();
                    item.setUserId(0);
                    item.setTitle(chunks.size() > 1 ? title + "（" + (i + 1) + "）" : title);
                    item.setContent(chunks.get(i));
                    item.setCategory("景点");
                    item.setSourceUrl(baseUrl);
                    item.setSourceTitle(title);
                    item.setSourceType("EXTERNAL_CRAWL");
                    item.setUpdatedAt(new Date());
                    knowledgeItemRepository.save(item);
                    savedCount++;
                }
            }

            Elements links = doc.select("a[href]");
            int linkCount = 0;
            for (Element link : links) {
                if (linkCount >= 5) break;
                String href = link.absUrl("href");
                if (href.isEmpty() || href.contains("#") || !href.startsWith("http")) continue;
                if (!href.contains("baike.baidu.com")) continue;
                try {
                    Document subDoc = fetchWithRetry(href, 1);
                    if (subDoc == null) continue;
                    String subTitle = htmlParser.extractTitle(subDoc);
                    String subContent = htmlParser.extractContent(subDoc);
                    if (subContent.length() < 100) continue;
                    KnowledgeItem subItem = new KnowledgeItem();
                    subItem.setUserId(0);
                    subItem.setTitle(subTitle);
                    subItem.setContent(subContent);
                    subItem.setCategory("景点");
                    subItem.setSourceUrl(href);
                    subItem.setSourceTitle(subTitle);
                    subItem.setSourceType("EXTERNAL_CRAWL");
                    subItem.setUpdatedAt(new Date());
                    knowledgeItemRepository.save(subItem);
                    savedCount++;
                    linkCount++;
                } catch (Exception ignored) {
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("爬取失败: " + e.getMessage(), e);
        }
        return savedCount;
    }

    private static final String[] USER_AGENTS = {
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36 Edg/124.0.0.0",
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"
    };

    private Document fetchWithRetry(String url, int retries) {
        for (int i = 0; i <= retries; i++) {
            try {
                String ua = USER_AGENTS[i % USER_AGENTS.length];
                Connection conn = Jsoup.connect(url)
                        .userAgent(ua)
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                        .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                        .header("Accept-Encoding", "gzip, deflate, br")
                        .header("Connection", "keep-alive")
                        .header("Upgrade-Insecure-Requests", "1")
                        .header("Sec-Fetch-Dest", "document")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Site", "none")
                        .header("Sec-Fetch-User", "?1")
                        .cookie("BAIDUID", "A" + System.currentTimeMillis() + ":FG=1")
                        .timeout(30000)
                        .followRedirects(true)
                        .maxBodySize(2 * 1024 * 1024)
                        .ignoreHttpErrors(true);
                return conn.get();
            } catch (Exception e) {
                System.err.println("[Crawler] fetch error (attempt " + (i+1) + "/" + (retries+1) + "): " + e.getClass().getSimpleName() + " - " + e.getMessage());
                if (i == retries) return null;
                try { Thread.sleep(3000L); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            }
        }
        return null;
    }
}
