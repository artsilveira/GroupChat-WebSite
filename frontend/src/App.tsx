import { BrowserRouter, Route, Routes } from 'react-router';
import { AccessPage } from './AccessPage';
import { CreatePage } from './CreatePage';
import { HistoryPage } from './HistoryPage';
import { HomePage } from './HomePage';
import { Layout } from './Layout';
import { LoginPage } from './LoginPage';
import { PeoplePage } from './PeoplePage';
import { EditPollPage, NewPollPage } from './PollForm';
import { PollPage } from './PollPage';
import { QuoteForm } from './QuoteForm';
import { QuotePage } from './QuotePage';

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<Layout />}>
          <Route path="/" element={<HomePage />} />
          <Route path="/pessoas" element={<PeoplePage />} />
          <Route path="/historia" element={<HistoryPage />} />
          <Route path="/criar" element={<CreatePage />} />
          <Route path="/frases/nova" element={<QuoteForm />} />
          <Route path="/frases/:id" element={<QuotePage />} />
          <Route path="/enquetes/nova" element={<NewPollPage />} />
          <Route path="/enquetes/:id" element={<PollPage />} />
          <Route path="/enquetes/:id/editar" element={<EditPollPage />} />
        </Route>
        <Route path="/entrar" element={<LoginPage />} />
        <Route path="/acesso" element={<AccessPage />} />
      </Routes>
    </BrowserRouter>
  );
}
