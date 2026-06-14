"""
External knowledge crawler - uses curl for HTTP (bypasses TLS fingerprinting),
BeautifulSoup for parsing, pymysql for import.
Mimics CrawlerServiceImpl + HtmlParser logic exactly.
"""
import subprocess
import re
import pymysql
from bs4 import BeautifulSoup

DB_CONFIG = {
    "host": "localhost", "port": 3306,
    "user": "root", "password": "123456",
    "database": "travel_agent_iter3",
    "charset": "utf8mb4"
}

# Curl has better TLS fingerprinting than Python requests for Chinese sites
CURL_HEADERS = [
    "-H", "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36",
    "-H", "Accept: text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8",
    "-H", "Accept-Language: zh-CN,zh;q=0.9,en;q=0.8",
]

TARGET_URLS = [
    "https://baike.baidu.com/item/%E8%A5%BF%E6%B9%96",      # 西湖
    "https://baike.baidu.com/item/%E6%95%85%E5%AE%AB",      # 故宫
    "https://baike.baidu.com/item/%E9%95%BF%E5%9F%8E",      # 长城
    "https://baike.baidu.com/item/%E4%B9%9D%E5%AF%A8%E6%B2%9F",  # 九寨沟
    "https://baike.baidu.com/item/%E6%A1%82%E6%9E%97",      # 桂林
    "https://baike.baidu.com/item/%E9%BB%84%E5%B1%B1",      # 黄山
    "https://baike.baidu.com/item/%E5%BC%A0%E5%AE%B6%E7%95%8C",  # 张家界
]

def fetch_page(url):
    """Fetch HTML via curl (bypasses TLS fingerprinting)."""
    result = subprocess.run(
        ["curl", "-s", "-L", "--max-time", "15", "--connect-timeout", "10"]
        + CURL_HEADERS + [url],
        capture_output=True, text=True, encoding='utf-8'
    )
    if result.returncode != 0 or not result.stdout:
        raise Exception(f"curl failed: {result.stderr}")
    if len(result.stdout) < 2000:
        raise Exception(f"Response too short ({len(result.stdout)} chars), likely blocked")
    return result.stdout

def extract_title(soup):
    title = soup.title.string if soup.title else ""
    if title:
        title = title.replace("_百度百科", "").replace("_Wikipedia", "").strip()
        if len(title) > 200:
            title = title[:200]
    return title if title else "未命名"

def extract_content(soup):
    # Remove noise (mirrors HtmlParser.java selectors exactly)
    noise_selectors = (
        "script, style, nav, footer, header, "
        ".nav, .footer, .header, .sidebar, .side-bar, "
        ".breadcrumb, .reference, .references, "
        ".catlinks, .mw-jump, .hatnote, .noprint, .metadata, "
        ".lemma-statistics, .anchor-list, .top-tip, .lemmaWgt-search, "
        ".after-content, .lemma-picture, .album-list, .summary-pic, "
        ".basicInfo-item, .lemmaWgt-lemmaCatalog"
    )
    for tag in soup.select(noise_selectors):
        tag.decompose()

    # Try content selectors (mirrors HtmlParser.java)
    content_selectors = (
        ".lemma-content, .main-content, [class*=para], "
        ".J-lemma-content, .lemma-container, #content, article, .content, "
        ".entry-content, .mw-parser-output, .wiki-content, main, .article-content"
    )
    content_els = soup.select(content_selectors)

    if content_els:
        texts = []
        for el in content_els:
            text = el.get_text().strip()
            if len(text) > 15:
                texts.append(text)
        result = "\n\n".join(texts)
        if len(result) > 100:
            return result.strip()

    body = soup.body
    return body.get_text().strip() if body else ""

def chunk_content(content, max_chars=2000):
    if len(content) <= max_chars:
        return [content]

    chunks = []
    paragraphs = content.split("\n\n")
    current = ""
    for para in paragraphs:
        para = para.strip()
        if not para:
            continue
        if len(current) + len(para) + 2 <= max_chars:
            current = (current + "\n\n" + para).strip() if current else para
        else:
            if current:
                chunks.append(current)
            if len(para) > max_chars:
                sentences = re.split(r'(?<=[。！？.!?])', para)
                current = ""
                for sent in sentences:
                    sent = sent.strip()
                    if not sent:
                        continue
                    if len(current) + len(sent) + 1 <= max_chars:
                        current = (current + sent).strip() if current else sent
                    else:
                        if current:
                            chunks.append(current)
                        current = sent
            else:
                current = para
    if current:
        chunks.append(current)
    return chunks

def main():
    conn = pymysql.connect(**DB_CONFIG)
    cursor = conn.cursor()

    total_saved = 0

    for url in TARGET_URLS:
        print(f"\n{'='*60}")
        print(f"URL: {url}")

        cursor.execute(
            "SELECT id FROM knowledge_items WHERE source_url = %s AND user_id = 2 LIMIT 1",
            (url,)
        )
        if cursor.fetchone():
            print(f"  SKIP: already exists")
            continue

        try:
            html = fetch_page(url)
            soup = BeautifulSoup(html, 'html.parser')
            title = extract_title(soup)
            content = extract_content(soup)

            print(f"  Title: {title}")
            print(f"  Content: {len(content)} chars")

            if len(content) < 100:
                print(f"  SKIP: content too short")
                continue

            chunks = chunk_content(content)
            print(f"  Chunks: {len(chunks)}")

            for i, chunk in enumerate(chunks):
                chunk_title = f"{title}（{i+1}）" if len(chunks) > 1 else title
                if len(chunk_title) > 200:
                    chunk_title = chunk_title[:200]

                cursor.execute("""
                    INSERT INTO knowledge_items
                    (user_id, title, content, category, source_url, source_title,
                     source_type, updated_at, created_time)
                    VALUES (%s, %s, %s, %s, %s, %s, %s, NOW(), NOW())
                """, (
                    2, chunk_title, chunk, "景点",
                    url, title, "EXTERNAL_CRAWL"
                ))
                total_saved += 1
                print(f"    Chunk {i+1}/{len(chunks)} saved (id={cursor.lastrowid}, {len(chunk)} chars)")

            conn.commit()

        except Exception as e:
            print(f"  ERROR: {e}")
            conn.rollback()

    cursor.close()
    conn.close()
    print(f"\n{'='*60}")
    print(f"Total saved: {total_saved} new knowledge items")
    print("Done! External knowledge base populated.")

if __name__ == "__main__":
    main()
