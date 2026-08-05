import { create } from 'zustand';
import { Video, PaginatedData } from '@/types/video';
import { getVideos, getVideoDetail } from '@/data/videos';

interface VideoState {
  // 视频列表
  videos: Video[];
  currentVideo: Video | null;
  loading: boolean;
  error: string | null;
  
  // 分页状态
  pagination: {
    current: number;
    pageSize: number;
    total: number;
    hasNext: boolean;
    hasPrev: boolean;
  };
  
  // 筛选状态
  filters: {
    category: string;
    tags: string[];
    keyword: string;
  };
  
  // 操作方法
  fetchVideos: (params?: {
    page?: number;
    pageSize?: number;
    category?: string;
    tags?: string[];
    keyword?: string;
  }) => Promise<void>;
  
  fetchVideoDetail: (id: string) => Promise<void>;
  
  setFilters: (filters: Partial<VideoState['filters']>) => void;
  
  clearFilters: () => void;
  
  resetPagination: () => void;
  
  // 互动操作
  likeVideo: (videoId: string) => void;
  unlikeVideo: (videoId: string) => void;
  favoriteVideo: (videoId: string) => void;
  unfavoriteVideo: (videoId: string) => void;
  
  // 缓存管理
  clearCache: () => void;
}

export const useVideoStore = create<VideoState>((set, get) => ({
  // 初始状态
  videos: [],
  currentVideo: null,
  loading: false,
  error: null,
  
  pagination: {
    current: 1,
    pageSize: 10,
    total: 0,
    hasNext: false,
    hasPrev: false
  },
  
  filters: {
    category: '',
    tags: [],
    keyword: ''
  },
  
  // 获取视频列表
  fetchVideos: async (params = {}) => {
    try {
      set({ loading: true, error: null });
      
      const { filters, pagination } = get();
      const mergedParams = {
        page: params.page || pagination.current,
        pageSize: params.pageSize || pagination.pageSize,
        category: params.category || filters.category,
        tags: params.tags || filters.tags,
        keyword: params.keyword || filters.keyword
      };
      
      const result = await getVideos(mergedParams);
      
      set({
        videos: result.list,
        pagination: {
          current: result.page,
          pageSize: result.pageSize,
          total: result.total,
          hasNext: result.hasNext,
          hasPrev: result.hasPrev
        },
        loading: false
      });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '获取视频列表失败',
        loading: false
      });
    }
  },
  
  // 获取视频详情
  fetchVideoDetail: async (id: string) => {
    try {
      set({ loading: true, error: null });
      
      const video = await getVideoDetail(id);
      
      set({
        currentVideo: video,
        loading: false
      });
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : '获取视频详情失败',
        loading: false
      });
    }
  },
  
  // 设置筛选条件
  setFilters: (newFilters) => {
    const { filters } = get();
    const updatedFilters = { ...filters, ...newFilters };
    
    set({ filters: updatedFilters });
    
    // 重置分页并重新获取数据
    get().resetPagination();
    get().fetchVideos();
  },
  
  // 清除筛选条件
  clearFilters: () => {
    set({
      filters: {
        category: '',
        tags: [],
        keyword: ''
      }
    });
    
    get().resetPagination();
    get().fetchVideos();
  },
  
  // 重置分页
  resetPagination: () => {
    set({
      pagination: {
        current: 1,
        pageSize: 10,
        total: 0,
        hasNext: false,
        hasPrev: false
      }
    });
  },
  
  // 点赞视频
  likeVideo: (videoId: string) => {
    const { videos } = get();
    const updatedVideos = videos.map(video => 
      video.id === videoId 
        ? { ...video, isLiked: true, likes: video.likes + 1 }
        : video
    );
    
    set({ videos: updatedVideos });
    
    // 如果当前显示的是视频详情，也更新当前视频
    const { currentVideo } = get();
    if (currentVideo && currentVideo.id === videoId) {
      set({
        currentVideo: {
          ...currentVideo,
          isLiked: true,
          likes: currentVideo.likes + 1
        }
      });
    }
  },
  
  // 取消点赞
  unlikeVideo: (videoId: string) => {
    const { videos } = get();
    const updatedVideos = videos.map(video => 
      video.id === videoId 
        ? { ...video, isLiked: false, likes: Math.max(0, video.likes - 1) }
        : video
    );
    
    set({ videos: updatedVideos });
    
    // 如果当前显示的是视频详情，也更新当前视频
    const { currentVideo } = get();
    if (currentVideo && currentVideo.id === videoId) {
      set({
        currentVideo: {
          ...currentVideo,
          isLiked: false,
          likes: Math.max(0, currentVideo.likes - 1)
        }
      });
    }
  },
  
  // 收藏视频
  favoriteVideo: (videoId: string) => {
    const { videos } = get();
    const updatedVideos = videos.map(video => 
      video.id === videoId 
        ? { ...video, isFavorited: true, favorites: video.favorites + 1 }
        : video
    );
    
    set({ videos: updatedVideos });
    
    // 如果当前显示的是视频详情，也更新当前视频
    const { currentVideo } = get();
    if (currentVideo && currentVideo.id === videoId) {
      set({
        currentVideo: {
          ...currentVideo,
          isFavorited: true,
          favorites: currentVideo.favorites + 1
        }
      });
    }
  },
  
  // 取消收藏
  unfavoriteVideo: (videoId: string) => {
    const { videos } = get();
    const updatedVideos = videos.map(video => 
      video.id === videoId 
        ? { ...video, isFavorited: false, favorites: Math.max(0, video.favorites - 1) }
        : video
    );
    
    set({ videos: updatedVideos });
    
    // 如果当前显示的是视频详情，也更新当前视频
    const { currentVideo } = get();
    if (currentVideo && currentVideo.id === videoId) {
      set({
        currentVideo: {
          ...currentVideo,
          isFavorited: false,
          favorites: Math.max(0, currentVideo.favorites - 1)
        }
      });
    }
  },
  
  // 清除缓存
  clearCache: () => {
    set({
      videos: [],
      currentVideo: null,
      loading: false,
      error: null,
      pagination: {
        current: 1,
        pageSize: 10,
        total: 0,
        hasNext: false,
        hasPrev: false
      }
    });
  }
}));