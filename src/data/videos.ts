import { Video, Category } from '@/types/video';

// 视频分类Mock数据
export const categories: Category[] = [
  {
    id: '1',
    name: '音乐',
    icon: 'music',
    color: '#FF6B6B',
    description: '音乐相关视频',
    videoCount: 156
  },
  {
    id: '2',
    name: '舞蹈',
    icon: 'dance',
    color: '#4ECDC4',
    description: '舞蹈表演视频',
    videoCount: 89
  },
  {
    id: '3',
    name: '游戏',
    icon: 'game',
    color: '#45B7D1',
    description: '游戏相关内容',
    videoCount: 234
  },
  {
    id: '4',
    name: '科技',
    icon: 'tech',
    color: '#96CEB4',
    description: '科技资讯教程',
    videoCount: 167
  },
  {
    id: '5',
    name: '美食',
    icon: 'food',
    color: '#FFEAA7',
    description: '美食制作分享',
    videoCount: 198
  },
  {
    id: '6',
    name: '旅行',
    icon: 'travel',
    color: '#DDA0DD',
    description: '旅行风光记录',
    videoCount: 145
  },
  {
    id: '7',
    name: '体育',
    icon: 'sports',
    color: '#98D8C8',
    description: '体育运动赛事',
    videoCount: 176
  },
  {
    id: '8',
    name: '搞笑',
    icon: 'comedy',
    color: '#F7DC6F',
    description: '搞笑娱乐内容',
    videoCount: 312
  }
];

// 视频Mock数据
export const mockVideos: Video[] = [
  {
    id: '1',
    title: '夏日海滩风光',
    description: '美丽的海滩日落，海浪轻拍着沙滩，远处海鸥飞翔，让人心旷神怡。',
    url: 'https://example.com/videos/beach-sunset.mp4',
    coverUrl: 'https://example.com/covers/beach-sunset.jpg',
    duration: 180,
    category: '旅行',
    tags: ['海滩', '日落', '自然', '风景'],
    author: {
      id: '1',
      name: '旅行者小王',
      avatar: 'https://example.com/avatars/user1.jpg'
    },
    views: 12580,
    likes: 892,
    favorites: 234,
    createdAt: '2024-01-15T10:30:00Z',
    updatedAt: '2024-01-15T10:30:00Z',
    isLiked: false,
    isFavorited: false,
    resolution: '1080p',
    bitrate: 3000,
    fileSize: 67500000
  },
  {
    id: '2',
    title: '美食制作教程 - 意大利面',
    description: '详细讲解如何制作正宗的意大利面，从选材到烹饪技巧，让你在家也能做出餐厅级别的美味。',
    url: 'https://example.com/videos/pasta-tutorial.mp4',
    coverUrl: 'https://example.com/covers/pasta-tutorial.jpg',
    duration: 600,
    category: '美食',
    tags: ['意大利面', '教程', '美食', '烹饪'],
    author: {
      id: '2',
      name: '美食达人',
      avatar: 'https://example.com/avatars/user2.jpg'
    },
    views: 25600,
    likes: 1847,
    favorites: 567,
    createdAt: '2024-01-14T15:45:00Z',
    updatedAt: '2024-01-14T15:45:00Z',
    isLiked: false,
    isFavorited: false,
    resolution: '720p',
    bitrate: 2500,
    fileSize: 112500000
  },
  {
    id: '3',
    title: '街舞表演 - 震撼全场',
    description: '精彩的街舞表演，动作流畅有力，节奏感强烈，展现了年轻人的活力与激情。',
    url: 'https://example.com/videos/street-dance.mp4',
    coverUrl: 'https://example.com/covers/street-dance.jpg',
    duration: 240,
    category: '舞蹈',
    tags: ['街舞', '表演', '舞蹈', '震撼'],
    author: {
      id: '3',
      name: '舞林高手',
      avatar: 'https://example.com/avatars/user3.jpg'
    },
    views: 34200,
    likes: 2891,
    favorites: 789,
    createdAt: '2024-01-13T20:15:00Z',
    updatedAt: '2024-01-13T20:15:00Z',
    isLiked: false,
    isFavorited: false,
    resolution: '1080p',
    bitrate: 4000,
    fileSize: 96000000
  },
  {
    id: '4',
    title: '音乐原创 - 城市夜晚',
    description: '一首原创的城市夜景音乐，融合了电子音乐元素，展现了现代都市的繁华与孤独。',
    url: 'https://example.com/videos/city-night.mp4',
    coverUrl: 'https://example.com/covers/city-night.jpg',
    duration: 210,
    category: '音乐',
    tags: ['原创', '音乐', '城市', '夜晚'],
    author: {
      id: '4',
      name: '音乐制作人',
      avatar: 'https://example.com/avatars/user4.jpg'
    },
    views: 18900,
    likes: 1456,
    favorites: 423,
    createdAt: '2024-01-12T18:30:00Z',
    updatedAt: '2024-01-12T18:30:00Z',
    isLiked: false,
    isFavorited: false,
    resolution: '720p',
    bitrate: 2800,
    fileSize: 58800000
  },
  {
    id: '5',
    title: '游戏实况 - 新手教程',
    description: '详细的游戏新手教程，从基础操作到高级技巧，让你快速上手这款热门游戏。',
    url: 'https://example.com/videos/game-tutorial.mp4',
    coverUrl: 'https://example.com/covers/game-tutorial.jpg',
    duration: 900,
    category: '游戏',
    tags: ['游戏', '教程', '新手', '实况'],
    author: {
      id: '5',
      name: '游戏主播',
      avatar: 'https://example.com/avatars/user5.jpg'
    },
    views: 45600,
    likes: 3892,
    favorites: 1023,
    createdAt: '2024-01-11T14:20:00Z',
    updatedAt: '2024-01-11T14:20:00Z',
    isLiked: false,
    isFavorited: false,
    resolution: '1080p',
    bitrate: 3500,
    fileSize: 157500000
  },
  {
    id: '6',
    title: '科技产品开箱 - 最新手机',
    description: '最新款手机的详细开箱体验，包括外观设计、硬件配置、软件功能等方面的详细介绍。',
    url: 'https://example.com/videos/phone-unboxing.mp4',
    coverUrl: 'https://example.com/covers/phone-unboxing.jpg',
    duration: 420,
    category: '科技',
    tags: ['开箱', '手机', '科技', '评测'],
    author: {
      id: '6',
      name: '科技达人',
      avatar: 'https://example.com/avatars/user6.jpg'
    },
    views: 28900,
    likes: 2156,
    favorites: 678,
    createdAt: '2024-01-10T16:45:00Z',
    updatedAt: '2024-01-10T16:45:00Z',
    isLiked: false,
    isFavorited: false,
    resolution: '1080p',
    bitrate: 3200,
    fileSize: 134400000
  },
  {
    id: '7',
    title: '搞笑短剧 - 办公室日常',
    description: '办公室日常搞笑短剧，展现了职场生活中的趣事，让人捧腹大笑。',
    url: 'https://example.com/videos/office-comedy.mp4',
    coverUrl: 'https://example.com/covers/office-comedy.jpg',
    duration: 180,
    category: '搞笑',
    tags: ['搞笑', '短剧', '办公室', '日常'],
    author: {
      id: '7',
      name: '搞笑达人',
      avatar: 'https://example.com/avatars/user7.jpg'
    },
    views: 52300,
    likes: 4567,
    favorites: 1345,
    createdAt: '2024-01-09T12:30:00Z',
    updatedAt: '2024-01-09T12:30:00Z',
    isLiked: false,
    isFavorited: false,
    resolution: '720p',
    bitrate: 2600,
    fileSize: 46800000
  },
  {
    id: '8',
    title: '健身教程 - 全身训练',
    description: '专业的全身健身训练教程，包括热身、力量训练、拉伸等完整环节。',
    url: 'https://example.com/videos/fitness-workout.mp4',
    coverUrl: 'https://example.com/covers/fitness-workout.jpg',
    duration: 360,
    category: '体育',
    tags: ['健身', '教程', '训练', '体育'],
    author: {
      id: '8',
      name: '健身教练',
      avatar: 'https://example.com/avatars/user8.jpg'
    },
    views: 22400,
    likes: 1678,
    favorites: 445,
    createdAt: '2024-01-08T09:15:00Z',
    updatedAt: '2024-01-08T09:15:00Z',
    isLiked: false,
    isFavorited: false,
    resolution: '1080p',
    bitrate: 3000,
    fileSize: 108000000
  }
];

// 模拟API延迟
export const delay = (ms: number) => new Promise(resolve => setTimeout(resolve, ms));

// 模拟获取视频列表
export const getVideos = async (params: {
  page?: number;
  pageSize?: number;
  category?: string;
  tags?: string[];
  keyword?: string;
} = {}) => {
  await delay(500); // 模拟网络延迟
  
  const {
    page = 1,
    pageSize = 10,
    category,
    tags,
    keyword
  } = params;
  
  let filteredVideos = [...mockVideos];
  
  // 按分类筛选
  if (category) {
    filteredVideos = filteredVideos.filter(video => video.category === category);
  }
  
  // 按标签筛选
  if (tags && tags.length > 0) {
    filteredVideos = filteredVideos.filter(video => 
      tags.some(tag => video.tags.includes(tag))
    );
  }
  
  // 按关键词搜索
  if (keyword) {
    filteredVideos = filteredVideos.filter(video =>
      video.title.toLowerCase().includes(keyword.toLowerCase()) ||
      video.description.toLowerCase().includes(keyword.toLowerCase()) ||
      video.tags.some(tag => tag.toLowerCase().includes(keyword.toLowerCase()))
    );
  }
  
  // 分页
  const startIndex = (page - 1) * pageSize;
  const endIndex = startIndex + pageSize;
  const paginatedVideos = filteredVideos.slice(startIndex, endIndex);
  
  return {
    list: paginatedVideos,
    total: filteredVideos.length,
    page,
    pageSize,
    hasNext: endIndex < filteredVideos.length,
    hasPrev: page > 1
  };
};

// 模拟获取视频详情
export const getVideoDetail = async (id: string) => {
  await delay(300);
  
  const video = mockVideos.find(v => v.id === id);
  if (!video) {
    throw new Error('Video not found');
  }
  
  return video;
};

// 模拟获取分类列表
export const getCategories = async () => {
  await delay(200);
  return categories;
};