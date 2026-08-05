import React, { useState, useEffect } from 'react';
import { View, Text, ScrollView } from '@tarojs/components';
import Taro from '@tarojs/taro';
import { Category } from '@/types/video';
import { categories } from '@/data/videos';
import { useVideoStore } from '@/store/video-store';
import SearchBar from '@/components/search-bar';
import Loading from '@/components/loading';
import styles from './index.module.scss';

const CategoryPage: React.FC = () => {
  const [selectedCategories, setSelectedCategories] = useState<string[]>([]);
  const [searchKeyword, setSearchKeyword] = useState('');
  const [loading, setLoading] = useState(false);
  
  const { fetchVideos, filters } = useVideoStore();

  // 分类配置
  const categoryConfig = [
    {
      id: 'music',
      name: '音乐',
      icon: '🎵',
      description: '音乐相关视频',
      color: 'categoryMusic',
      videoCount: 156
    },
    {
      id: 'dance',
      name: '舞蹈',
      icon: '💃',
      description: '舞蹈表演视频',
      color: 'categoryDance',
      videoCount: 89
    },
    {
      id: 'game',
      name: '游戏',
      icon: '🎮',
      description: '游戏相关内容',
      color: 'categoryGame',
      videoCount: 234
    },
    {
      id: 'tech',
      name: '科技',
      icon: '💻',
      description: '科技资讯教程',
      color: 'categoryTech',
      videoCount: 167
    },
    {
      id: 'food',
      name: '美食',
      icon: '🍜',
      description: '美食制作分享',
      color: 'categoryFood',
      videoCount: 198
    },
    {
      id: 'travel',
      name: '旅行',
      icon: '✈️',
      description: '旅行风光记录',
      color: 'categoryTravel',
      videoCount: 145
    },
    {
      id: 'sports',
      name: '体育',
      icon: '⚽',
      description: '体育运动赛事',
      color: 'categorySports',
      videoCount: 176
    },
    {
      id: 'comedy',
      name: '搞笑',
      icon: '😄',
      description: '搞笑娱乐内容',
      color: 'categoryComedy',
      videoCount: 312
    }
  ];

  // 初始化
  useEffect(() => {
    // 可以在这里加载用户之前的分类选择
  }, []);

  // 处理分类选择
  const handleCategorySelect = (categoryId: string) => {
    const isSelected = selectedCategories.includes(categoryId);
    
    if (isSelected) {
      setSelectedCategories(selectedCategories.filter(id => id !== categoryId));
    } else {
      setSelectedCategories([...selectedCategories, categoryId]);
    }
  };

  // 清除选择
  const handleClearSelection = () => {
    setSelectedCategories([]);
  };

  // 处理搜索
  const handleSearch = async (keyword: string) => {
    setSearchKeyword(keyword);
    
    // 应用筛选条件
    await fetchVideos({
      page: 1,
      pageSize: 10,
      category: selectedCategories.length > 0 ? selectedCategories[0] : undefined,
      tags: selectedCategories.length > 1 ? selectedCategories.slice(1) : undefined,
      keyword: keyword
    });
    
    // 跳转到首页查看结果
    Taro.switchTab({
      url: '/pages/index/index'
    });
  };

  // 查看分类详情
  const handleViewCategory = (categoryId: string) => {
    Taro.navigateTo({
      url: `/pages/category-detail/index?category=${encodeURIComponent(categoryId)}`
    });
  };

  // 获取分类颜色
  const getCategoryColor = (categoryId: string) => {
    const category = categoryConfig.find(cat => cat.id === categoryId);
    return category ? category.color : '';
  };

  return (
    <View className={styles.categoryContainer}>
      {/* 头部 */}
      <View className={styles.categoryHeader}>
        <Text className={styles.categoryTitle}>视频分类</Text>
        
        {/* 搜索栏 */}
        <SearchBar
          placeholder="搜索分类或关键词"
          value={searchKeyword}
          onChange={setSearchKeyword}
          onSearch={handleSearch}
          showSuggestions={false}
        />
      </View>

      {/* 分类网格 */}
      <ScrollView scrollY className={styles.categoryContent}>
        <View className={styles.categoryGrid}>
          {categoryConfig.map((category) => (
            <View
              key={category.id}
              className={`${styles.categoryItem} ${selectedCategories.includes(category.id) ? 'selected' : ''} ${getCategoryColor(category.id)}`}
              onClick={() => handleCategorySelect(category.id)}
            >
              <View className={styles.categoryIcon}>
                {category.icon}
              </View>
              
              <Text className={styles.categoryName}>
                {category.name}
              </Text>
              
              <Text className={styles.categoryCount}>
                {category.videoCount} 个视频
              </Text>
              
              <Text className={styles.categoryDescription}>
                {category.description}
              </Text>
            </View>
          ))}
        </View>

        {/* 已选择的分类 */}
        {selectedCategories.length > 0 && (
          <View className={styles.selectedCategories}>
            <Text className={styles.selectedTitle}>
              已选择的分类 ({selectedCategories.length})
            </Text>
            
            <View className={styles.selectedList}>
              {selectedCategories.map((categoryId) => {
                const category = categoryConfig.find(cat => cat.id === categoryId);
                return category ? (
                  <View
                    key={categoryId}
                    className={styles.selectedTag}
                    onClick={() => handleCategorySelect(categoryId)}
                  >
                    <Text>{category.icon} {category.name}</Text>
                    <Text className={styles.tagRemove}>×</Text>
                  </View>
                ) : null;
              })}
            </View>
            
            <View className={styles.buttonGroup}>
              <View 
                className={styles.clearButton}
                onClick={handleClearSelection}
              >
                清除选择
              </View>
              
              <View 
                className={styles.searchButton}
                onClick={() => {
                  fetchVideos({
                    page: 1,
                    pageSize: 10,
                    category: selectedCategories.length > 0 ? selectedCategories[0] : undefined,
                    tags: selectedCategories.length > 1 ? selectedCategories.slice(1) : undefined,
                    keyword: searchKeyword
                  });
                  
                  Taro.switchTab({
                    url: '/pages/index/index'
                  });
                }}
              >
                查看视频
              </View>
            </View>
          </View>
        )}

        {/* 使用说明 */}
        <View className={styles.instructions}>
          <Text className={styles.instructionsTitle}>使用说明</Text>
          <Text className={styles.instructionsText}>
            1. 点击分类卡片选择感兴趣的分类
          </Text>
          <Text className={styles.instructionsText}>
            2. 可以选择多个分类进行组合筛选
          </Text>
          <Text className={styles.instructionsText}>
            3. 使用搜索功能查找特定内容
          </Text>
          <Text className={styles.instructionsText}>
            4. 点击"查看视频"查看筛选结果
          </Text>
        </View>
      </ScrollView>
    </View>
  );
};

export default CategoryPage;