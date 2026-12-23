import { BrowserRouter, Route, Routes } from 'react-router';
import { HomePage } from './HomePage';
import { LoginPage } from './LoginPage';

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/entrar" element={<LoginPage />} />
      </Routes>
    </BrowserRouter>
  );
}
