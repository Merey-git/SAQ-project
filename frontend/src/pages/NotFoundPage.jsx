import { Link } from 'react-router-dom';
import PageHeader from '../components/PageHeader.jsx';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';

export default function NotFoundPage() {
  useDocumentTitle('Страница не найдена');
  return (
    <div className="container narrow">
      <PageHeader title="Страница не найдена" description="Возможно, ссылка устарела или в адресе опечатка." />
      <Link className="btn btn-primary" to="/">На главную</Link>
    </div>
  );
}
