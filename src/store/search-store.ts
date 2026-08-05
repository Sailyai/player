import { create } from 'zustand';
import { SearchHistory } from '@/types/video';
import { 
  getSearchHistory, 
  addSearchHistory, 
  deleteSearchHistory, 
  clearSearchHistory,
  getHotSearch,
  searchVideos
} from '@/data/search';

interface SearchState {
  // 搜索历史
  history: SearchHistory[];
  
  // 热门搜索
  hotSearch: string[];
  
  // 搜索结果
  results: any[];
  loading: boolean;
  error: string | null;
  
  // 当前搜索状态
  currentKeyword: string;
  isSearching: boolean;
  
  // 操作方法
  fetchHistory: () => Promise<void>;
  addToHistory: (keyword: string) => Promise<void>;
  removeFromHistory: (id: string) => Promise<void>;
  clearHistory: () => Promise<void>;
  
  fetchHotSearch: () => Promise<void>;
  
  search: (keyword: string, page?: number, pageSize?: number) => Promise<void>;
  
  // 状态管理
  clearResults: () => void;
  clearError: () => void;
  clearAll: () => void;
}

export const useSearchStore = create<SearchState>((set, get) => ({
  // 初始状态
  history: [],
  hotSearch: [],
  results: [],
  loading: false,
  error: null,
  currentKeyword: '',
  isSearching: false,
  
  // 获取搜索历史
  fetchHistory: async () => {
    try {
      const history = await getSearchHistory();
      set({ history });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '获取搜索历史失败'
      });
    }
  },
  
  // 添加搜索历史
  addToHistory: async (keyword: string) => {
    try {
      // 如果关键词为空，不添加
      if (!keyword.trim()) return;
      
      const { history } = get();
      
      // 检查是否已存在
      const existing = history.find(item => item.keyword === keyword);
      if (existing) {
        // 更新时间并重新排序
        const updatedHistory = history
          .filter(item => item.id !== existing.id)
          .concat({
            ...existing,
            createdAt: new Date().toISOString()
          })
          .sort((a, b) => 
            new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
          );
        
        set({ history: updatedHistory });
      } else {
        // 添加新的搜索历史
        const newHistory = await addSearchHistory(keyword);
        const updatedHistory = [newHistory, ...history]
          .slice(0, 20); // 限制最多20条
        
        set({ history: updatedHistory });
      }
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '添加搜索历史失败'
      });
    }
  },
  
  // 从历史中删除
  removeFromHistory: async (id: string) => {
    try {
      await deleteSearchHistory(id);
      
      const { history } = get();
      const updatedHistory = history.filter(item => item.id !== id);
      
      set({ history: updatedHistory });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '删除搜索历史失败'
      });
    }
  },
  
  // 清空搜索历史
  clearHistory: async () => {
    try {
      await clearSearchHistory();
      set({ history: [] });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '清空搜索历史失败'
      });
    }
  },
  
  // 获取热门搜索
  fetchHotSearch: async () => {
    try {
      const hotSearch = await getHotSearch();
      set({ hotSearch });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '获取热门搜索失败'
      });
    }
  },
  
  // 执行搜索
  search: async (keyword: string, page: number = 1, pageSize: number = 10) => {
    try {
      set({ 
        loading: true, 
        error: null, 
        currentKeyword: keyword,
        isSearching: true 
      });
      
      // 添加到搜索历史
      await get().addToHistory(keyword);
      
      const results = await searchVideos(keyword, page, pageSize);
      
      set({
        results: results.list,
        loading: false,
        isSearching: false
      });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '搜索失败',
        loading: false,
        isSearching: false
      });
    }
  },
  
  // 清除搜索结果
  clearResults: () => {
    set({ 
      results: [],
      currentKeyword: '',
      isSearching: false 
    });
  },
  
  // 清除错误
  clearError: () => {
    set({ error: null });
  },
  
  // 清除所有状态
  clearAll: () => {
    set({
      history: [],
      hotSearch: [],
      results: [],
      loading: false,
      error: null,
      currentKeyword: '',
      isSearching: false
    });
  }
}));