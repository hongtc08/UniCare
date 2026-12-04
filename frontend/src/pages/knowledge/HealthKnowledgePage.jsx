import { useCallback, useState } from "react";
import { ArrowUpRight, BookOpen, Search } from "lucide-react";
import { handbookApi } from "../../api/handbookApi";
import Modal from "../../components/Modal";
import { useAppointmentQuery } from "../../hooks/useAppointmentQuery";
import "./HealthKnowledgePage.css";

const topics = {
  STRESS_MANAGEMENT: "Quản lý căng thẳng",
  RELAXATION: "Thư giãn",
  SLEEP_HYGIENE: "Cải thiện giấc ngủ",
  ANXIETY_COPING: "Đối phó lo âu",
  EMOTION_BALANCE: "Cân bằng cảm xúc",
};
const dateFormat = new Intl.DateTimeFormat("vi-VN", { dateStyle: "medium", timeZone: "Asia/Ho_Chi_Minh" });

function articleDate(date) {
  const value = new Date(date);
  return date && !Number.isNaN(value.getTime()) ? <time dateTime={date}>{dateFormat.format(value)}</time> : null;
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
      <p className="handbook-meta">{topics[data.topic] && <span>{topics[data.topic]}</span>}{articleDate(data.publishedAt)}</p>
      <p className="handbook-article-body">{data.content}</p>
    </>}
  </Modal>;
}

export default function HealthKnowledgePage() {
  const [draft, setDraft] = useState("");
  const [keyword, setKeyword] = useState("");
  const [topic, setTopic] = useState("");
  const [articleId, setArticleId] = useState(null);
  const request = useCallback((signal) => handbookApi.list({ keyword, topic }, signal), [keyword, topic]);
  const { data, loading, error, reload } = useAppointmentQuery(request);

  return <section className="handbook-page" aria-labelledby="handbook-title">
    <header><h1 id="handbook-title">Cẩm nang sức khỏe tinh thần</h1>
      <p>Tìm bài viết về cảm xúc, giấc ngủ và cách chăm sóc sức khỏe tinh thần.</p>
    </header>
    <div className="handbook-filters">
      <form role="search" aria-label="Tìm trong cẩm nang" onSubmit={(event) => { event.preventDefault(); setKeyword(draft.trim()); }}>
        <label className="form-field"><span>Tìm theo từ khóa</span>
          <input type="search" value={draft} onChange={(event) => {
            setDraft(event.target.value);
            if (!event.target.value.trim()) setKeyword("");
          }} placeholder="Ví dụ: giấc ngủ" />
        </label>
        <button type="submit" className="button primary"><Search size={17} aria-hidden="true" /> Tìm kiếm</button>
      </form>
      <div className="handbook-topics" role="group" aria-label="Chủ đề bài viết">
        {[["", "Tất cả"], ...Object.entries(topics)].map(([value, label]) =>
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
          setDraft(""); setKeyword(""); setTopic("");
        }}>Xóa bộ lọc</button>}
      </div> : <ul className="handbook-list">
        {data.map((article) => <li key={article.id}><article>
          <p className="handbook-meta">{topics[article.topic] && <span>{topics[article.topic]}</span>}{articleDate(article.publishedAt)}</p>
          <h2>{article.title}</h2>
          {(article.summary || article.content) && <p className="handbook-excerpt">{article.summary || article.content}</p>}
          <button type="button" className="button secondary" onClick={() => setArticleId(article.id)}
            aria-label={`Đọc bài: ${article.title}`}>Đọc bài <ArrowUpRight size={16} aria-hidden="true" /></button>
        </article></li>)}
      </ul>}
    {articleId != null && <HandbookArticle id={articleId} onClose={() => setArticleId(null)} />}
  </section>;
}
