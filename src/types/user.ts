// 用户相关类型定义
export interface User {
  id: string;
  username: string;
  nickname: string;
  avatar: string;
  bio: string;
  email?: string;
  phone?: string;
  gender?: 'male' | 'female' | 'other';
  birthday?: string;
  location?: string;
  website?: string;
  followers: number;
  following: number;
  videosCount: number;
  favoritesCount: number;
  createdAt: string;
  updatedAt: string;
  isActive: boolean;
  lastLoginAt?: string;
}

// 用户设置类型
export interface UserSettings {
  id: string;
  userId: string;
  theme: 'light' | 'dark' | 'auto';
  language: 'zh-CN' | 'zh-TW' | 'en-US';
  autoplay: boolean;
  autoplayNext: boolean;
  downloadQuality: '480p' | '720p' | '1080p' | '4k';
  downloadPath: string;
  notification: {
    likes: boolean;
    comments: boolean;
    follows: boolean;
    system: boolean;
  };
  privacy: {
    profileVisible: boolean;
    activityVisible: boolean;
    downloadHistoryVisible: boolean;
  };
  createdAt: string;
  updatedAt: string;
}

// 用户统计类型
export interface UserStats {
  totalViews: number;
  totalLikes: number;
  totalComments: number;
  totalFavorites: number;
  totalUploads: number;
  totalWatchTime: number; // 总观看时长（秒）
  favoriteCategories: string[];
  mostActiveHours: number[]; // 最活跃时段
  recentActivity: {
    type: 'upload' | 'like' | 'comment' | 'favorite' | 'follow';
    targetId: string;
    targetName: string;
    createdAt: string;
  }[];
}

// 用户关系类型
export interface UserRelation {
  id: string;
  userId: string;
  targetUserId: string;
  type: 'follow' | 'block' | 'mute';
  createdAt: string;
}

// 消息类型
export interface Message {
  id: string;
  type: 'like' | 'comment' | 'follow' | 'system';
  fromUserId: string;
  fromUser: User;
  toUserId: string;
  content: string;
  relatedVideoId?: string;
  relatedVideo?: Video;
  isRead: boolean;
  createdAt: string;
}

// 通知设置类型
export interface NotificationSettings {
  push: boolean;
  email: boolean;
  browser: boolean;
  sound: boolean;
  vibration: boolean;
  frequency: 'immediate' | 'daily' | 'weekly';
  categories: {
    likes: boolean;
    comments: boolean;
    follows: boolean;
    mentions: boolean;
    system: boolean;
  };
}