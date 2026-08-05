import React, { useState, useEffect, useRef } from 'react';
import { View, Text, ScrollView } from '@tarojs/components';
import Taro from '@tarojs/taro';
import { Video } from '@/types/video';
import { useVideoStore } from '@/store/video-store';
import VideoCard from '@/components/video-card';
import Loading from '@/components/loading';
import SearchBar from '@/components/search-bar';
import styles from './index.module.scss';

interface FavoriteVideo extends Video {
  favoriteId: string;
  favoritedAt: string;
}

const FavoritesPage: React.FC = () => {
  const [currentTab, setCurrentTab] = useState('all');
  const [selectedVideos, setSelectedVideos] = useState<string[]>([]);
  const [isBatchMode, setIsBatchMode] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const scrollRef = useRef<ScrollView>(null);
  
  // 模拟收藏数据
  const [favorites, setFavorites] = useState<FavoriteVideo[]>([
    {
      ...mockVideos[0],
      favoriteId: '1',
      favoritedAt: '2024-01-15T10:30:00Z'
    },
    {
      ...mockVideos[1],
      favoriteId: '2',
      favoritedAt: '2024-01-14T15:45:00Z'
    },
    {
      ...mockVideos[2],
      favoriteId: '3',
      favoritedAt: '2024-01-13T20:15:00Z'
    }
  ]);

  // 状态管理
  const {
    videos,
    loading,
    error,
    pagination,
    fetchVideos,
    unfavoriteVideo
  } = useVideoStore();

  // 分类列表
  const categories = [
    { id: 'all', name: '全部' },
    { id: 'music', name: '音乐' },
    { id: 'dance', name: '舞蹈' },
    { id: 'game', name: '游戏' },
    { id: 'tech', name: '科技' },
    { id: 'food', name: '美食' },
    { id: 'travel', name: '旅行' },
    { id: 'sports', name: '体育' },
    { id: 'comedy', name: '搞笑' }
  ];

  // 初始化数据
  useEffect(() => {
    loadFavorites();
  }, []);

  // 加载收藏列表
  const loadFavorites = async (isRefresh = false) => {
    try {
      if (isRefresh) {
        setRefreshing(true);
      }
      
      // 这里应该从API获取收藏列表
      // 暂时使用模拟数据
      await new Promise(resolve => setTimeout(resolve, 500));
      
      if (isRefresh) {
        setRefreshing(false);
        // 滚动到顶部
        scrollRef.current?.scrollTop?.(0);
      }
    } catch (error) {
      console.error('加载收藏列表失败:', error);
      setRefreshing(false);
    }
  };

  // 下拉刷新
  const onRefresh = async () => {
    await loadFavorites(true);
  };

  // 上拉加载更多
  const onLoadMore = async () => {
    // 这里可以加载更多收藏
  };

  // 切换分类
  const handleTabChange = (tab: string) => {
    setCurrentTab(tab);
    setSelectedVideos([]);
    setIsBatchMode(false);
  };

  // 处理搜索
  const handleSearch = async (keyword: string) => {
    // 搜索收藏
    const filtered = favorites.filter(video =>
      video.title.toLowerCase().includes(keyword.toLowerCase()) ||
      video.description.toLowerCase().includes(keyword.toLowerCase())
    );
    
    // 这里应该更新状态管理中的数据
    console.log('搜索结果:', filtered);
  };

  // 处理视频播放
  const handlePlay = (video: Video) => {
    Taro.navigateTo({
      url: `/pages/video-detail/index?id=${video.id}`
    });
  };

  // 处理视频点击
  const handleVideoClick = (video: Video) => {
    if (isBatchMode) {
      handleVideoSelect(video.id);
    } else {
      Taro.navigateTo({
        url: `/pages/video-detail/index?id=${video.id}`
      });
    }
  };

  // 处理视频选择
  const handleVideoSelect = (videoId: string) => {
    const isSelected = selectedVideos.includes(videoId);
    
    if (isSelected) {
      setSelectedVideos(selectedVideos.filter(id => id !== videoId));
    } else {
      setSelectedVideos([...selectedVideos, videoId]);
    }
    
    // 如果没有选中任何视频，退出批量模式
    if (selectedVideos.length === 1 && !isSelected) {
      setIsBatchMode(false);
    }
  };

  // 全选/取消全选
  const handleSelectAll = () => {
    if (selectedVideos.length === favorites.length) {
      setSelectedVideos([]);
    } else {
      setSelectedVideos(favorites.map(video => video.id));
    }
  };

  // 删除收藏
  const handleDeleteFavorite = async (videoId: string) => {
    try {
      // 调用删除收藏API
      await unfavoriteVideo(videoId);
      
      // 更新本地状态
      setFavorites(favorites.filter(video => video.id !== videoId));
      
      Taro.showToast({
        title: '已取消收藏',
        icon: 'success'
      });
    } catch (error) {
      Taro.showToast({
        title: '取消收藏失败',
        icon: 'error'
      });
    }
  };

  // 批量删除收藏
  const handleBatchDelete = async () => {
    if (selectedVideos.length === 0) return;
    
    try {
      // 批量调用删除收藏API
      for (const videoId of selectedVideos) {
        await unfavoriteVideo(videoId);
      }
      
      // 更新本地状态
      setFavorites(favorites.filter(video => !selectedVideos.includes(video.id)));
      
      setSelectedVideos([]);
      setIsBatchMode(false);
      
      Taro.showToast({
        title: `已删除 ${selectedVideos.length} 个收藏`,
        icon: 'success'
      });
    } catch (error) {
      Taro.showToast({
        title: '批量删除失败',
        icon: 'error'
      });
    }
  };

  // 批量播放
  const handleBatchPlay = () => {
    if (selectedVideos.length === 0) return;
    
    // 播放第一个选中的视频
    const firstVideo = favorites.find(video => video.id === selectedVideos[0]);
    if (firstVideo) {
      Taro.navigateTo({
        url: `/pages/video-detail/index?id=${firstVideo.id}`
      });
    }
    
    // 清除选择并退出批量模式
    setSelectedVideos([]);
    setIsBatchMode(false);
  };

  // 分享收藏
  const handleShareFavorites = () => {
    Taro.showShareMenu({
      withShareTicket: true,
      menus: ['shareAppMessage', 'shareTimeline']
    });
  };

  // 退出批量模式
  const exitBatchMode = () => {
    setSelectedVideos([]);
    setIsBatchMode(false);
  };

  // 按分类筛选收藏
  const filteredFavorites = currentTab === 'all' 
    ? favorites 
    : favorites.filter(video => video.category === currentTab);

  return (
    <View className={styles.favoritesContainer}>
      {/* 头部 */}
      <View className={styles.favoritesHeader}>
        <Text className={styles.favoritesTitle}>我的收藏</Text>
        
        {/* 搜索栏 */}
        <SearchBar 
          placeholder="搜索收藏的视频"
          onSearch={handleSearch}
        />
        
        {/* 分类标签 */}
        <View className={styles.favoritesTabs}>
          {categories.map((category) => (
            <View
              key={category.id}
              className={`${styles.favoritesTab} ${currentTab === category.id ? 'active' : ''}`}
              onClick={() => handleTabChange(category.id)}
            >
              {category.name}
            </View>
          ))}
        </View>
      </View>

      {/* 内容区域 */}
      <ScrollView
        ref={scrollRef}
        className={styles.favoritesContent}
        scrollY
        scrollTop={0}
        lowerThreshold={100}
        upperThreshold={50}
        onScrollToLower={onLoadMore}
        enablePullDownRefresh
        refresherEnabled
        refresherTriggered={refreshing}
        onRefresherRefresh={onRefresh}
      >
        {/* 收藏列表 */}
        {filteredFavorites.length > 0 ? (
          <View className={styles.favoritesList}>
            {filteredFavorites.map((video) => (
              <View 
                key={video.favoriteId}
                className={styles.favoriteItem}
                onClick={() => handleVideoClick(video)}
              >
                <View className={styles.favoriteContent}>
                  {/* 视频封面 */}
                  <View className={styles.favoriteCover}>
                    <Image 
                      className={styles.coverImage}
                      src={video.coverUrl}
                      mode='aspectFill'
                      lazyLoad
                    />
                    <Text className={styles.duration}>
                      {formatTime(video.duration)}
                    </Text>
                  </View>
                  
                  {/* 视频信息 */}
                  <View className={styles.favoriteInfo}>
                    <View>
                      <Text className={styles.favoriteTitle}>
                        {video.title}
                      </Text>
                      
                      <View className={styles.favoriteMeta}>
                        <View className={styles.author}>
                          <Image 
                            className={styles.avatar}
                            src={video.author.avatar}
                            mode='aspectFill'
                          />
                          <Text className={styles.authorName}>
                            {video.author.name}
                          </Text>
                        </View>
                        
                        <View className={styles.stats}>
                          <View className={styles.stat}>
                            <Text className={styles.statValue}>
                              {formatNumber(video.views)}
                            </Text>
                          </View>
                          <View className={styles.stat}>
                            <Text className={styles.statValue}>
                              {formatNumber(video.favorites)}
                            </Text>
                          </View>
                        </View>
                      </View>
                    </View>
                    
                    {/* 操作按钮 */}
                    <View className={styles.favoriteActions}>
                      <View 
                        className={`${styles.actionButton} play`}
                        onClick={(e) => {
                          e.stopPropagation();
                          handlePlay(video);
                        }}
                      >
                        <Text className={styles.actionText}>播放</Text>
                      </View>
                      
                      <View 
                        className={`${styles.actionButton} unfavorite`}
                        onClick={(e) => {
                          e.stopPropagation();
                          handleDeleteFavorite(video.id);
                        }}
                      >
                        <Text className={styles.actionText}>取消收藏</Text>
                      </View>
                      
                      <View 
                        className={`${styles.actionButton} share`}
                        onClick={(e) => {
                          e.stopPropagation();
                          Taro.showShareMenu({
                            withShareTicket: true,
                            menus: ['shareAppMessage', 'shareTimeline']
                          });
                        }}
                      >
                        <Text className={styles.actionText}>分享</Text>
                      </View>
                    </View>
                  </View>
                </View>
              </View>
            ))}
          </View>
        ) : (
          <Loading
            empty="暂无收藏视频"
            onRefresh={loadFavorites}
          />
        )}
      </ScrollView>

      {/* 批量操作栏 */}
      {isBatchMode && (
        <View className={`${styles.batchActions} visible`}>
          <View className={styles.batchSelectAll}>
            <View 
              className={`${styles.selectCheckbox} ${selectedVideos.length === favorites.length ? 'checked' : ''}`}
              onClick={handleSelectAll}
            />
            <Text className={styles.batchSelectText}>
              全选
            </Text>
            <Text className={styles.batchSelectedCount}>
              ({selectedVideos.length}/{favorites.length})
            </Text>
          </View>
          
          <View className={styles.batchButtons}>
            <View 
              className={`${styles.batchButton} play`}
              onClick={handleBatchPlay}
            >
              播放
            </View>
            <View 
              className={`${styles.batchButton} delete`}
              onClick={handleBatchDelete}
            >
              删除
            </View>
            <View 
              className={styles.batchButton}
              onClick={exitBatchMode}
            >
              完成
            </View>
          </View>
        </View>
      )}

      {/* 底部操作栏 */}
      <View className={styles.favoritesFooter}>
        <button 
          className={styles.footerButton}
          onClick={() => setIsBatchMode(!isBatchMode)}
        >
          {isBatchMode ? '退出批量' : '批量管理'}
        </button>
        
        <button 
          className={styles.footerButton}
          onClick={handleShareFavorites}
        >
          分享收藏
        </button>
      </View>
    </View>
  );
};

export default FavoritesPage;