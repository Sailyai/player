import { User, UserSettings, UserStats } from '@/types/user';

// 用户Mock数据
export const mockUser: User = {
  id: '1',
  username: 'video_lover',
  nickname: '视频爱好者',
  avatar: 'https://example.com/avatars/current-user.jpg',
  bio: '热爱生活，喜欢分享美好时光的视频创作者',
  email: 'user@example.com',
  phone: '13800138000',
  gender: 'male',
  birthday: '1990-01-01',
  location: '北京',
  website: 'https://example.com',
  followers: 1256,
  following: 892,
  videosCount: 45,
  favoritesCount: 234,
  createdAt: '2023-01-01T00:00:00Z',
  updatedAt: '2024-01-15T10:30:00Z',
  isActive: true,
  lastLoginAt: '2024-01-15T10:30:00Z'
};

// 用户设置Mock数据
export const mockUserSettings: UserSettings = {
  id: '1',
  userId: '1',
  theme: 'dark',
  language: 'zh-CN',
  autoplay: true,
  autoplayNext: true,
  downloadQuality: '1080p',
  downloadPath: '/downloads',
  notification: {
    likes: true,
    comments: true,
    follows: true,
    system: true
  },
  privacy: {
    profileVisible: true,
    activityVisible: false,
    downloadHistoryVisible: true
  },
  createdAt: '2023-01-01T00:00:00Z',
  updatedAt: '2024-01-15T10:30:00Z'
};

// 用户统计Mock数据
export const mockUserStats: UserStats = {
  totalViews: 125680,
  totalLikes: 8920,
  totalComments: 2340,
  totalFavorites: 456,
  totalUploads: 45,
  totalWatchTime: 89520, // 总观看时长（秒）
  favoriteCategories: ['旅行', '美食', '音乐'],
  mostActiveHours: [20, 21, 22, 19], // 晚上7-10点最活跃
  recentActivity: [
    {
      type: 'upload',
      targetId: '46',
      targetName: '最新旅行vlog',
      createdAt: '2024-01-15T10:30:00Z'
    },
    {
      type: 'like',
      targetId: '39',
      targetName: '美食制作教程',
      createdAt: '2024-01-14T15:45:00Z'
    },
    {
      type: 'favorite',
      targetId: '32',
      targetName: '街舞表演',
      createdAt: '2024-01-13T20:15:00Z'
    },
    {
      type: 'follow',
      targetId: 'user123',
      targetName: '科技达人',
      createdAt: '2024-01-12T18:30:00Z'
    }
  ]
};

// 模拟用户相关API
export const delay = (ms: number) => new Promise(resolve => setTimeout(resolve, ms));

// 获取用户信息
export const getUserInfo = async (): Promise<User> => {
  await delay(300);
  return mockUser;
};

// 更新用户信息
export const updateUserInfo = async (userData: Partial<User>): Promise<User> => {
  await delay(500);
  return { ...mockUser, ...userData };
};

// 获取用户设置
export const getUserSettings = async (): Promise<UserSettings> => {
  await delay(200);
  return mockUserSettings;
};

// 更新用户设置
export const updateUserSettings = async (settings: Partial<UserSettings>): Promise<UserSettings> => {
  await delay(400);
  return { ...mockUserSettings, ...settings };
};

// 获取用户统计
export const getUserStats = async (): Promise<UserStats> => {
  await delay(600);
  return mockUserStats;
};

// 获取用户关注列表
export const getUserFollowing = async (page: number = 1, pageSize: number = 20) => {
  await delay(300);
  const mockFollowing = [
    { id: 'user123', name: '科技达人', avatar: 'https://example.com/avatars/user123.jpg' },
    { id: 'user456', name: '美食博主', avatar: 'https://example.com/avatars/user456.jpg' },
    { id: 'user789', name: '旅行达人', avatar: 'https://example.com/avatars/user789.jpg' }
  ];
  
  const startIndex = (page - 1) * pageSize;
  const endIndex = startIndex + pageSize;
  const paginatedFollowing = mockFollowing.slice(startIndex, endIndex);
  
  return {
    list: paginatedFollowing,
    total: mockFollowing.length,
    page,
    pageSize,
    hasNext: endIndex < mockFollowing.length,
    hasPrev: page > 1
  };
};

// 获取用户粉丝列表
export const getUserFollowers = async (page: number = 1, pageSize: number = 20) => {
  await delay(300);
  const mockFollowers = [
    { id: 'user321', name: '视频新手', avatar: 'https://example.com/avatars/user321.jpg' },
    { id: 'user654', name: '音乐爱好者', avatar: 'https://example.com/avatars/user654.jpg' },
    { id: 'user987', name: '舞蹈粉丝', avatar: 'https://example.com/avatars/user987.jpg' }
  ];
  
  const startIndex = (page - 1) * pageSize;
  const endIndex = startIndex + pageSize;
  const paginatedFollowers = mockFollowers.slice(startIndex, endIndex);
  
  return {
    list: paginatedFollowers,
    total: mockFollowers.length,
    page,
    pageSize,
    hasNext: endIndex < mockFollowers.length,
    hasPrev: page > 1
  };
};

// 关注用户
export const followUser = async (userId: string): Promise<void> => {
  await delay(400);
  console.log(`Follow user: ${userId}`);
};

// 取消关注用户
export const unfollowUser = async (userId: string): Promise<void> => {
  await delay(400);
  console.log(`Unfollow user: ${userId}`);
};

// 检查是否关注
export const checkFollow = async (userId: string): Promise<boolean> => {
  await delay(200);
  return Math.random() > 0.5; // 模拟随机结果
};