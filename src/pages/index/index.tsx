import React, { useState, useEffect, useRef } from 'react';
import { View, Text, ScrollView } from '@tarojs/components';
import Taro, { useRouter } from '@tarojs/taro';
import { Video } from '@/types/video';
import { useVideoStore } from '@/store/video-store';
import { useSearchStore } from '@/store/search-store';
import VideoCard from '@/components/video-card';
import SearchBar from '@/components/search-bar';
import Loading from '@/components/loading';
import styles from './index.module.scss';

const Index: React.FC = () => {
  const router = useRouter();
  const [currentTab, setCurrentTab] = useState('all');
  const [refreshing, setRefreshing] = useState(false);
  const scrollRef = useRef<ScrollView>(null);
  
  // 状态管理
  const {
    videos,
    loading,
    error,
    pagination,
    fetchVideos,
    likeVideo,
    unlikeVideo,
    favoriteVideo,
    unfavoriteVideo
  } = useVideoStore();
  
  const { search, addToHistory } = useSearchStore();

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
    loadVideos();
  }, []);

  // 加载视频列表
  const loadVideos = async (isRefresh = false) => {
    try {
      if (isRefresh) {
        setRefreshing(true);
      }
      
      await fetchVideos({
        page: isRefresh ? 1 : pagination.current,
        pageSize: pagination.pageSize,
        category: currentTab === 'all' ? undefined : currentTab,
        keyword: ''
      });
      
      if (isRefresh) {
        setRefreshing(false);
        // 滚动到顶部
        scrollRef.current?.scrollTop?.(0);
      }
    } catch (error) {
      console.error('加载视频列表失败:', error);
      setRefreshing(false);
    }
  };

  // 下拉刷新
  const onRefresh = async () => {
    await loadVideos(true);
  };

  // 上拉加载更多
  const onLoadMore = async () => {
    if (loading || !pagination.hasNext) return;
    
    await fetchVideos({
      page: pagination.current + 1,
      pageSize: pagination.pageSize,
      category: currentTab === 'all' ? undefined : currentTab,
      keyword: ''
    });
  };

  // 切换分类
  const handleTabChange = (tab: string) => {
    setCurrentTab(tab);
    // 重置分页并重新加载数据
    fetchVideos({
      page: 1,
      pageSize: pagination.pageSize,
      category: tab === 'all' ? undefined : tab,
      keyword: ''
    });
  };

  // 处理搜索
  const handleSearch = async (keyword: string) => {
    await addToHistory(keyword);
    await search(keyword);
    // 搜索后跳转到搜索页面
    Taro.navigateTo({
      url: `/pages/search/index?keyword=${encodeURIComponent(keyword)}`
    });
  };

  // 处理视频播放
  const handlePlay = (video: Video) => {
    Taro.navigateTo({
      url: `/pages/video-detail/index?id=${video.id}`
    });
  };

  // 处理视频点击
  const handleVideoClick = (video: Video) => {
    Taro.navigateTo({
      url: `/pages/video-detail/index?id=${video.id}`
    });
  };

  // 处理分享
  const handleShare = (video: Video) => {
    Taro.showShareMenu({
      withShareTicket: true,
      menus: ['shareAppMessage', 'shareTimeline']
    });
  };

  if (error && videos.length === 0) {
    return (
      <View className={styles.homeContainer}>
        <View className={styles.homeHeader}>
          <Text className={styles.homeTitle}>视频播放器</Text>
          <SearchBar 
            placeholder="搜索视频、用户、标签"
            onSearch={handleSearch}
          />
        </View>
        
        <View className={styles.homeContent}>
          <Loading 
            error={error}
            onRetry={loadVideos}
            empty="暂无视频"
          />
        </View>
      </View>
    );
  }

  return (
    <View className={styles.homeContainer}>
      {/* 头部 */}
      <View className={styles.homeHeader}>
        <Text className={styles.homeTitle}>视频播放器</Text>
        <SearchBar 
          placeholder="搜索视频、用户、标签"
          onSearch={handleSearch}
        />
        
        {/* 分类标签 */}
        <View className={styles.homeTabs}>
          {categories.map((category) => (
            <View
              key={category.id}
              className={`${styles.homeTab} ${currentTab === category.id ? 'active' : ''}`}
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
        className={styles.homeContent}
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
        {/* 瀑布流视频列表 */}
        <View className={styles.waterfallContainer}>
          {videos.map((video) => (
            <View key={video.id} className={styles.waterfallItem}>
              <VideoCard
                video={video}
                variant="vertical"
                showActions={true}
                showTags={true}
                showCategory={true}
                onPlay={handlePlay}
                onLike={likeVideo}
                onUnlike={unlikeVideo}
                onFavorite={favoriteVideo}
                onUnfavorite={unfavoriteVideo}
                onClick={handleVideoClick}
                onShare={handleShare}
              />
            </View>
          ))}
        </View>

        {/* 加载状态 */}
        <Loading
          loading={loading}
          type="card-skeleton"
          text="正在加载更多视频..."
          hasMore={pagination.hasNext}
          onLoadMore={onLoadMore}
        />

        {/* 底部提示 */}
        {!pagination.hasNext && videos.length > 0 && (
          <View className={styles.refreshContainer}>
            <Text className={styles.refreshText}>没有更多了</Text>
          </View>
        )}
      </ScrollView>

      {/* 底部操作栏 */}
      <View className={styles.homeFooter}>
        <button 
          className={styles.footerButton}
          onClick={() => Taro.navigateTo({ url: '/pages/search/index' })}
        >
          发现更多
        </button>
      </View>
    </View>
  );
};

export default Index;