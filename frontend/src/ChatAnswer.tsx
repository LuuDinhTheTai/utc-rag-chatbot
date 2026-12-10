import Markdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import { safeUrl } from './features/shared';

export default function ChatAnswer({ content }: { content: string }) {
  return <div className="message-body answer-content">
    <Markdown skipHtml disallowedElements={['img']} remarkPlugins={[remarkGfm]}
      urlTransform={url => safeUrl(url) ?? ''}
      components={{
        a: ({ href, children }) => href
          ? <a href={href} target="_blank" rel="noopener noreferrer">{children}</a>
          : <span>{children}</span>,
        table: ({ children }) => <div className="answer-table" tabIndex={0}
          role="region" aria-label="Bảng trong câu trả lời"><table>{children}</table></div>,
      }}>
      {content}
    </Markdown>
  </div>;
}
