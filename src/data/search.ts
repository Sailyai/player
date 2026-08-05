import { SearchHistory } from '@/types/video';

// 搜索历史Mock数据
export const mockSearchHistory: SearchHistory[] = [
  {
    id: '1',
    keyword: '旅行',
    createdAt: '2024-01-15T10:30:00Z'
  },
  {
    id: '2',
    keyword: '美食制作',
    createdAt: '2024-01-14T15:45:00Z'
  },
  {
    id: '3',
    keyword: '街舞',
    createdAt: '2024-01-13T20:15:00Z'
  },
  {
    id: '4',
    keyword: '音乐原创',
    createdAt: '2024-01-12T18:30:00Z'
  },
  {
    id: '5',
    keyword: '游戏教程',
    createdAt: '2024-01-11T14:20:00Z'
  }
];

// 热门搜索关键词
export const hotSearchKeywords = [
  '旅行',
  '美食',
  '音乐',
  '舞蹈',
  '游戏',
  '科技',
  '健身',
  '搞笑',
  '教程',
  '原创'
];

// 搜索建议
export const searchSuggestions = (keyword: string) => {
  const suggestions = [
    '旅行攻略',
    '美食教程',
    '音乐原创',
    '舞蹈教学',
    '游戏实况',
    '科技评测',
    '健身训练',
    '搞笑短剧',
    '编程教程',
    '摄影技巧'
  ];
  
  return suggestions
    .filter(item => item.includes(keyword))
    .slice(0, 5);
};

// 模拟搜索API
export const delay = (ms: number) => new Promise(resolve => setTimeout(resolve, ms));

// 获取搜索历史
export const getSearchHistory = async (): Promise<SearchHistory[]> => {
  await delay(200);
  return [...mockSearchHistory].sort((a, b) => 
    new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
  );
};

// 添加搜索历史
export const addSearchHistory = async (keyword: string): Promise<SearchHistory> => {
  await delay(300);
  
  // 检查是否已存在
  const existing = mockSearchHistory.find(item => item.keyword === keyword);
  if (existing) {
    // 更新时间
    existing.createdAt = new Date().toISOString();
    return existing;
  }
  
  // 创建新的搜索历史
  const newHistory: SearchHistory = {
    id: Date.now().toString(),
    keyword,
    createdAt: new Date().toISOString()
  };
  
  mockSearchHistory.unshift(newHistory);
  
  // 限制历史记录数量
  if (mockSearchHistory.length > 20) {
    mockSearchHistory.pop();
  }
  
  return newHistory;
};

// 删除搜索历史
export const deleteSearchHistory = async (id: string): Promise<void> => {
  await delay(200);
  const index = mockSearchHistory.findIndex(item => item.id === id);
  if (index > -1) {
    mockSearchHistory.splice(index, 1);
  }
};

// 清空搜索历史
export const clearSearchHistory = async (): Promise<void> => {
  await delay(300);
  mockSearchHistory.length = 0;
};

// 获取热门搜索
export const getHotSearch = async () => {
  await delay(200);
  return hotSearchKeywords;
};

// 执行搜索
export const searchVideos = async (keyword: string, page: number = 1, pageSize: number = 10) => {
  await delay(500);
  
  // 这里应该调用实际的搜索API
  // 为了演示，我们返回一些模拟数据
  const mockResults = [
    {
      id: '1',
      title: `${keyword}相关视频1`,
      description: `这是关于${keyword}的精彩内容`,
      url: 'https://example.com/videos/video1.mp4',
      coverUrl: 'https://example.com/covers/video1.jpg',
      duration: 180,
      category: '综合',
      tags: [keyword],
      author: {
        id: '1',
        name: '创作者1',
        avatar: 'https://example.com/avatars/user1.jpg'
      },
      views: 1000,
      likes: 100,
      favorites: 50,
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
      isLiked: false,
      isFavorited: false
    },
    {
      id: '2',
      title: `${keyword}相关视频2`,
      description: `更多关于${keyword}的内容`,
      url: 'https://example.com/videos/video2.mp4',
      coverUrl: 'https://example.com/covers/video2.jpg',
      duration: 240,
      category: '综合',
      tags: [keyword],
      author: {
        id: '2',
        name: '创作者2',
        avatar: 'https://example.com/avatars/user2.jpg'
      },
      views: 2000,
      likes: 200,
      favorites: 100,
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
      isLiked: false,
      isFavorited: false
    }
  ];
  
  return {
    list: mockResults,
    total: mockResults.length,
    page,
    pageSize,
    hasNext: false,
    hasPrev: false
  };
};