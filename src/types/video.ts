// 视频相关类型定义
export interface Video {
  id: string;
  title: string;
  description: string;
  url: string;
  coverUrl: string;
  duration: number; // 视频时长（秒）
  category: string;
  tags: string[];
  author: {
    id: string;
    name: string;
    avatar: string;
  };
  views: number; // 播放量
  likes: number; // 点赞数
  favorites: number; // 收藏数
  createdAt: string; // 创建时间
  updatedAt: string; // 更新时间
  isLiked: boolean; // 当前用户是否点赞
  isFavorited: boolean; // 当前用户是否收藏
  resolution?: '480p' | '720p' | '1080p' | '4k'; // 清晰度
  bitrate?: number; // 码率
  fileSize?: number; // 文件大小（字节）
}

// 视频分类类型
export interface Category {
  id: string;
  name: string;
  icon: string;
  color: string;
  description: string;
  videoCount: number;
}

// 用户类型
export interface User {
  id: string;
  username: string;
  nickname: string;
  avatar: string;
  bio: string;
  followers: number;
  following: number;
  createdAt: string;
}

// 搜索相关类型
export interface SearchResult {
  videos: Video[];
  total: number;
  page: number;
  pageSize: number;
}

// 搜索历史类型
export interface SearchHistory {
  id: string;
  keyword: string;
  createdAt: string;
}

// 播放历史类型
export interface PlayHistory {
  id: string;
  videoId: string;
  video: Video;
  progress: number; // 播放进度（秒）
  duration: number; // 视频总时长（秒）
  watchedAt: string; // 观看时间
  completed: boolean; // 是否完成观看
}

// 收藏类型
export interface Favorite {
  id: string;
  videoId: string;
  video: Video;
  createdAt: string;
}

// API 响应类型
export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T;
}

// 分页参数类型
export interface PaginationParams {
  page: number;
  pageSize: number;
  category?: string;
  tags?: string[];
  keyword?: string;
}

// 分页响应类型
export interface PaginatedResponse<T> {
  list: T[];
  total: number;
  page: number;
  pageSize: number;
  hasNext: boolean;
  hasPrev: boolean;
}