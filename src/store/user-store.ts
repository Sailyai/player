import { create } from 'zustand';
import { User, UserSettings, UserStats } from '@/types/user';
import { 
  getUserInfo, 
  updateUserInfo, 
  getUserSettings, 
  updateUserSettings, 
  getUserStats 
} from '@/data/user';

interface UserState {
  // 用户信息
  user: User | null;
  settings: UserSettings | null;
  stats: UserStats | null;
  
  // 加载状态
  loading: boolean;
  error: string | null;
  
  // 操作方法
  fetchUser: () => Promise<void>;
  updateUser: (userData: Partial<User>) => Promise<void>;
  fetchSettings: () => Promise<void>;
  updateSettings: (settings: Partial<UserSettings>) => Promise<void>;
  fetchStats: () => Promise<void>;
  
  // 清除状态
  clearUser: () => void;
  clearSettings: () => void;
  clearStats: () => void;
  clearAll: () => void;
}

export const useUserStore = create<UserState>((set, get) => ({
  // 初始状态
  user: null,
  settings: null,
  stats: null,
  loading: false,
  error: null,
  
  // 获取用户信息
  fetchUser: async () => {
    try {
      set({ loading: true, error: null });
      
      const user = await getUserInfo();
      
      set({
        user,
        loading: false
      });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '获取用户信息失败',
        loading: false
      });
    }
  },
  
  // 更新用户信息
  updateUser: async (userData: Partial<User>) => {
    try {
      const { user } = get();
      
      if (!user) {
        throw new Error('用户信息不存在');
      }
      
      const updatedUser = await updateUserInfo(userData);
      
      set({
        user: updatedUser
      });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '更新用户信息失败'
      });
    }
  },
  
  // 获取用户设置
  fetchSettings: async () => {
    try {
      set({ loading: true, error: null });
      
      const settings = await getUserSettings();
      
      set({
        settings,
        loading: false
      });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '获取用户设置失败',
        loading: false
      });
    }
  },
  
  // 更新用户设置
  updateSettings: async (settings: Partial<UserSettings>) => {
    try {
      const { settings: currentSettings } = get();
      
      if (!currentSettings) {
        throw new Error('用户设置不存在');
      }
      
      const updatedSettings = await updateUserSettings(settings);
      
      set({
        settings: updatedSettings
      });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '更新用户设置失败'
      });
    }
  },
  
  // 获取用户统计
  fetchStats: async () => {
    try {
      set({ loading: true, error: null });
      
      const stats = await getUserStats();
      
      set({
        stats,
        loading: false
      });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '获取用户统计失败',
        loading: false
      });
    }
  },
  
  // 清除用户信息
  clearUser: () => {
    set({ user: null });
  },
  
  // 清除用户设置
  clearSettings: () => {
    set({ settings: null });
  },
  
  // 清除用户统计
  clearStats: () => {
    set({ stats: null });
  },
  
  // 清除所有用户相关状态
  clearAll: () => {
    set({
      user: null,
      settings: null,
      stats: null,
      loading: false,
      error: null
    });
  }
}));