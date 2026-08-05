// 通用类型定义
export interface ApiResponse<T = any> {
  code: number;
  message: string;
  data: T;
}

export interface PaginatedData<T> {
  list: T[];
  total: number;
  page: number;
  pageSize: number;
  hasNext: boolean;
  hasPrev: boolean;
}

export interface PaginationParams {
  page: number;
  pageSize: number;
  [key: string]: any;
}

export interface SortParams {
  field: string;
  order: 'asc' | 'desc';
}

export interface FilterParams {
  [key: string]: any;
}

// 通用状态类型
export interface LoadingState {
  loading: boolean;
  error?: string | null;
}

export interface ErrorState {
  hasError: boolean;
  error: string | null;
}

// 通用分页Hook类型
export interface UsePaginationResult<T> {
  data: T[];
  loading: boolean;
  error: string | null;
  pagination: {
    current: number;
    pageSize: number;
    total: number;
    hasNext: boolean;
    hasPrev: boolean;
  };
  refresh: () => void;
  loadMore: () => void;
  goToPage: (page: number) => void;
  setPageSize: (size: number) => void;
}

// 通用表单类型
export interface FormField {
  name: string;
  value: any;
  required?: boolean;
  validator?: (value: any) => string | null;
}

export interface FormState {
  fields: FormField[];
  isValid: boolean;
  errors: { [key: string]: string | null };
}

// 通用文件类型
export interface FileInfo {
  id: string;
  name: string;
  size: number;
  type: string;
  url: string;
  createdAt: string;
  updatedAt: string;
}

// 通用配置类型
export interface AppConfig {
  debug: boolean;
  version: string;
  environment: 'development' | 'production' | 'test';
  apiBaseUrl: string;
  uploadUrl: string;
  cdnUrl: string;
  maxFileSize: number;
  allowedFileTypes: string[];
  supportedVideoFormats: string[];
  supportedImageFormats: string[];
}

// 通用工具类型
export type DeepPartial<T> = {
  [P in keyof T]?: T[P] extends object ? DeepPartial<T[P]> : T[P];
};

export type Optional<T, K extends keyof T> = Omit<T, K> & Partial<Pick<T, K>>;

export type RequiredFields<T, K extends keyof T> = T & Required<Pick<T, K>>;

// 通用事件类型
export interface BaseEvent {
  id: string;
  timestamp: number;
  type: string;
}

export interface ClickEvent extends BaseEvent {
  element: string;
  page: string;
  action: string;
}

export interface VideoEvent extends BaseEvent {
  videoId: string;
  action: 'play' | 'pause' | 'end' | 'progress' | 'like' | 'favorite' | 'share';
  duration?: number;
  progress?: number;
}

// 通用统计类型
export interface AnalyticsData {
  totalViews: number;
  totalUsers: number;
  totalVideos: number;
  totalUploads: number;
  activeUsers: number;
  topVideos: Array<{
    id: string;
    title: string;
    views: number;
    likes: number;
  }>;
  topCategories: Array<{
    id: string;
    name: string;
    count: number;
  }>;
  dailyStats: Array<{
    date: string;
    views: number;
    users: number;
    uploads: number;
  }>;
}