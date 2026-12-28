import { BrowserRouter } from 'react-router-dom'
import { ThemeProvider } from '@/contexts/ThemeContext'
import { SearchProvider } from '@/contexts/SearchContext'
import Layout from '@components/Layout/Layout'
import SearchModal from '@components/Search/SearchModal'
import AppRoutes from './AppRoutes'

function App() {
  const basename = import.meta.env.PROD ? '/quo-vadis' : '/'
  
  return (
    <ThemeProvider>
      <SearchProvider>
        <BrowserRouter basename={basename}>
          <Layout>
            <AppRoutes />
          </Layout>
          <SearchModal />
        </BrowserRouter>
      </SearchProvider>
    </ThemeProvider>
  )
}

export default App
