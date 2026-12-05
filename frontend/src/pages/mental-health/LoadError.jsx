export default function LoadError({ error, reload }) {
  return <div className="mental-load-error">
    <p role="alert">{error}</p>
    <div className="mental-actions"><button type="button" className="button secondary" onClick={reload}>Thử lại</button></div>
  </div>;
}
