import React from 'react';
import ReactDOM from 'react-dom/client';
import { App } from './App.js';
import { ThemeProvider } from './theme/theme.js';
import { M3ShapeDefs } from './components/m3/Shapes.js';
import './index.css';

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <ThemeProvider>
      <M3ShapeDefs />
      <App />
    </ThemeProvider>
  </React.StrictMode>
);
