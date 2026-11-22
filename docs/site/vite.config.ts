import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import path from 'path'

// https://vite.dev/config/
export default defineConfig(({ mode }) => ({
  plugins: [react()],
  resolve: {
    alias: {
      '@': path.resolve(import.meta.dirname, './src'),
      '@components': path.resolve(import.meta.dirname, './src/components'),
      '@pages': path.resolve(import.meta.dirname, './src/pages'),
      '@utils': path.resolve(import.meta.dirname, './src/utils'),
      '@hooks': path.resolve(import.meta.dirname, './src/hooks'),
      '@styles': path.resolve(import.meta.dirname, './src/styles'),
      '@data': path.resolve(import.meta.dirname, './src/data'),
    }
  },
  base: mode === 'production' ? '/quo-vadis/' : '/',
  build: {
    outDir: 'dist',
    assetsDir: 'assets',
    rollupOptions: {
      output: {
        codeSplitting: {
          groups: [
            { name: 'react-vendor', test: /node_modules[\\/](react|react-dom|react-router|react-router-dom|scheduler)[\\/]/ },
            { name: 'highlight', test: /node_modules[\\/]highlight\.js[\\/]/ },
            { name: 'search', test: /node_modules[\\/]flexsearch[\\/]/ },
          ],
        }
      }
    }
  }
}))
