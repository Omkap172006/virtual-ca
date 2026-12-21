import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import App from './App';
import { AuthProvider } from './context/AuthContext';
import './i18n';
import './styles/tokens.css';
import './styles/ui.css';
import './styles.css';
import './styles/shell.css';
import './styles/dashboard.css';
import './styles/reportsHub.css';
import './styles/accounting.css';
import './styles/operational.css';

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <BrowserRouter>
      <AuthProvider>
        <App />
      </AuthProvider>
    </BrowserRouter>
  </React.StrictMode>
);
