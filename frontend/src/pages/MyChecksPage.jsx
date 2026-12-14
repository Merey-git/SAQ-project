import { useState } from 'react';
import { Link } from 'react-router-dom';
import { checksApi } from '../api/endpoints.js';
import ChecksTable from '../components/ChecksTable.jsx';
import PageHeader from '../components/PageHeader.jsx';
import Pagination from '../components/Pagination.jsx';
import { EmptyState, ErrorState, LoadingState } from '../components/States.jsx';
import { DEFAULT_PAGE_SIZE } from '../config.js';
import { useAsync } from '../hooks/useAsync.js';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';

export default function MyChecksPage() {
  useDocumentTitle('Мои проверки');
  const [page, setPage] = useState(0);
  const { data, loading, error, reload } = useAsync(
    (signal) => checksApi.my({ page, size: DEFAULT_PAGE_SIZE }, signal), [page]);

  return (
    <div className="container">
      <PageHeader title="Мои проверки" description="Объявления, которые вы проверяли после входа в систему." />
      {loading && !data && <LoadingState />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && !error && (data.content.length === 0 ? (
        <EmptyState title="Проверок пока нет" text="Проверьте первое объявление — оно появится здесь."
          action={<Link className="btn btn-primary" to="/">Проверить объявление</Link>} />
      ) : (
        <>
          <ChecksTable checks={data.content} />
          <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements}
            onChange={setPage} />
        </>
      ))}
    </div>
  );
}
