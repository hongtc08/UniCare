import { useCallback, useEffect, useRef, useState } from "react";
import { ArrowRight, BookOpen, Clock3, Heart, Leaf, Moon, Search, Wind, X } from "lucide-react";
import { handbookApi } from "../../api/handbookApi";
import Modal from "../../components/Modal";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import "./HealthKnowledgePage.css";

const topics = {
  STRESS_MANAGEMENT: { label: "Quản lý căng thẳng", Icon: Wind },
  RELAXATION: { label: "Thư giãn", Icon: Leaf },
  SLEEP_HYGIENE: { label: "Cải thiện giấc ngủ", Icon: Moon },
  ANXIETY_COPING: { label: "Đối phó lo âu", Icon: Wind },
  EMOTION_BALANCE: { label: "Cân bằng cảm xúc", Icon: Heart },
};
const dateFormat = new Intl.DateTimeFormat("vi-VN", { dateStyle: "medium", timeZone: "Asia/Ho_Chi_Minh" });

function ArticleMetadata({ article }) {
  const date = new Date(article.publishedAt);
  const minutes = article.content?.trim() ? Math.ceil(article.content.trim().split(/\s+/u).length / 200) : 0;
  return <div className="handbook-meta">
    {article.publishedAt && Number.isFinite(date.getTime()) && <time dateTime={article.publishedAt}>{dateFormat.format(date)}</time>}
    {minutes > 0 && <span className="handbook-reading-time"><Clock3 size={14} aria-hidden="true" /> {minutes} phút đọc</span>}
  </div>;
}

function TopicBadge({ topic }) {
  return topics[topic] && <span className="handbook-topic-badge" data-topic={topic}>{topics[topic].label}</span>;
}

function ArticleCard({ article, onOpen }) {
  const Icon = topics[article.topic]?.Icon ?? BookOpen;
  return <article className="handbook-card">
    <div className="handbook-cover" data-topic={article.topic} aria-hidden="true">
      <Icon size={40} strokeWidth={1.5} />
      {article.coverImageUrl && <img src={article.coverImageUrl} alt="" loading="lazy" referrerPolicy="no-referrer"
        onError={(event) => { event.currentTarget.hidden = true; }} />}
    </div>
    <div className="handbook-card-body">
      <TopicBadge topic={article.topic} />
      <h2>{article.title}</h2>
      {(article.summary || article.content) && <p className="handbook-excerpt">{article.summary || article.content}</p>}
      <footer className="handbook-card-footer">
        <ArticleMetadata article={article} />
        <button type="button" className="handbook-open" onClick={onOpen}
          aria-label={`Đọc bài: ${article.title}`}>Đọc bài <ArrowRight size={16} aria-hidden="true" /></button>
      </footer>
    </div>
  </article>;
}

function QueryError({ error, reload }) {
  return <div className="handbook-state">
    <p role="alert">{error}</p>
    <button type="button" className="button secondary" onClick={reload}>Thử lại</button>
  </div>;
}

function HandbookArticle({ id, onClose }) {
  const request = useCallback((signal) => handbookApi.detail(id, signal), [id]);
  const { data, loading, error, reload } = useAppointmentQuery(request);
  return <Modal isOpen title={loading || error ? "Đọc bài viết" : data.title} onClose={onClose} className="handbook-dialog">
    {loading ? <p role="status">Đang tải bài viết…</p> : error ? <QueryError error={error} reload={reload} /> : <>
      <div className="handbook-article-meta"><TopicBadge topic={data.topic} /><ArticleMetadata article={data} /></div>
      <p className="handbook-article-body">{data.content}</p>
    </>}
  </Modal>;
}

export default function HealthKnowledgePage() {
  const [draft, setDraft] = useState("");
  const [keyword, setKeyword] = useState("");
  const [topic, setTopic] = useState("");
  const [articleId, setArticleId] = useState(null);
  const search = useRef(null);
  const query = draft.trim();
  useEffect(() => {
    const timeout = window.setTimeout(() => setKeyword(query), 280);
    return () => window.clearTimeout(timeout);
  }, [query]);
  const request = useCallback((signal) => handbookApi.list({ keyword, topic }, signal), [keyword, topic]);
  const { data, loading, error, reload } = useAppointmentQuery(request);

  function clearSearch() {
    setDraft("");
    setKeyword("");
    search.current?.focus();
  }

  return <section className="handbook-page" aria-labelledby="handbook-title">
    <header><h1 id="handbook-title">Cẩm nang sức khỏe tinh thần</h1>
      <p>Tìm bài viết về cảm xúc, giấc ngủ và cách chăm sóc sức khỏe tinh thần.</p>
    </header>
    <div className="handbook-filters">
      <form role="search" aria-label="Tìm trong cẩm nang" onSubmit={(event) => {
        event.preventDefault();
        setKeyword(query);
      }}>
        <label htmlFor="handbook-keyword">Tìm theo từ khóa</label>
        <div className="handbook-search">
          <Search className="handbook-search-icon" size={18} aria-hidden="true" />
          <input ref={search} id="handbook-keyword" type="search" value={draft} onChange={(event) => {
            setDraft(event.target.value);
            if (!event.target.value.trim()) setKeyword("");
          }} placeholder="Ví dụ: giấc ngủ" />
          {draft && <button className="handbook-clear" type="button" aria-label="Xóa từ khóa" onClick={clearSearch}>
            <X size={17} aria-hidden="true" />
          </button>}
        </div>
      </form>
      <div className="handbook-topics" role="group" aria-label="Chủ đề bài viết">
        <button type="button" aria-pressed={!topic} onClick={() => setTopic("")}>Tất cả</button>
        {Object.entries(topics).map(([value, { label }]) =>
          <button type="button" key={value} aria-pressed={topic === value} onClick={() => setTopic(value)}>{label}</button>
        )}
      </div>
    </div>
    {loading ? <p role="status">Đang tải cẩm nang…</p>
      : error ? <QueryError error={error} reload={reload} />
      : data.length === 0 ? <div className="handbook-state">
        <BookOpen size={23} aria-hidden="true" />
        <p>{keyword || topic ? "Không tìm thấy bài viết phù hợp." : "Chưa có bài viết được công bố."}</p>
        {(keyword || topic) && <button className="button secondary" type="button" onClick={() => {
          clearSearch();
          setTopic("");
        }}>Xóa bộ lọc</button>}
      </div> : <ul className="handbook-list">
        {data.map((article) => <li key={article.id}><ArticleCard article={article} onOpen={() => setArticleId(article.id)} /></li>)}
      </ul>}
    {articleId != null && <HandbookArticle id={articleId} onClose={() => setArticleId(null)} />}
  </section>;
}
