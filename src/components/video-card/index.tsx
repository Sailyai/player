import React, { useState } from 'react';
import { View, Text, Image, Button } from '@tarojs/components';
import Taro from '@tarojs/taro';
import { Video } from '@/types/video';
import { formatTime, formatNumber, formatDate } from '@/utils/format';
import styles from './index.module.scss';

interface VideoCardProps {
  video: Video;
  variant?: 'vertical' | 'horizontal';
  showActions?: boolean;
  showTags?: boolean;
  showCategory?: boolean;
  onPlay?: (video: Video) => void;
  onLike?: (videoId: string) => void;
  onFavorite?: (videoId: string) => void;
  onShare?: (video: Video) => void;
  onClick?: (video: Video) => void;
}

const VideoCard: React.FC<VideoCardProps> = ({
  video,
  variant = 'vertical',
  showActions = true,
  showTags = false,
  showCategory = false,
  onPlay,
  onLike,
  onFavorite,
  onShare,
  onClick
}) => {
  const [isLiked, setIsLiked] = useState(video.isLiked);
  const [isFavorited, setIsFavorited] = useState(video.isFavorited);

  const handlePlay = () => {
    if (onPlay) {
      onPlay(video);
    } else {
      Taro.navigateTo({
        url: `/pages/video-detail/index?id=${video.id}`
      });
    }
  };

  const handleLike = (e: React.MouseEvent) => {
    e.stopPropagation();
    const newLikedState = !isLiked;
    setIsLiked(newLikedState);
    
    if (onLike) {
      onLike(video.id);
    }
  };

  const handleFavorite = (e: React.MouseEvent) => {
    e.stopPropagation();
    const newFavoritedState = !isFavorited;
    setIsFavorited(newFavoritedState);
    
    if (onFavorite) {
      onFavorite(video.id);
    }
  };

  const handleShare = (e: React.MouseEvent) => {
    e.stopPropagation();
    if (onShare) {
      onShare(video);
    }
  };

  const handleClick = () => {
    if (onClick) {
      onClick(video);
    } else {
      Taro.navigateTo({
        url: `/pages/video-detail/index?id=${video.id}`
      });
    }
  };

  return (
    <View 
      className={`${styles.videoCard} ${variant}`}
      onClick={handleClick}
    >
      {/* 视频封面 */}
      <View className={styles.videoCover}>
        <Image 
          className={styles.coverImage}
          src={video.coverUrl}
          mode='aspectFill'
          lazyLoad
        />
        
        {/* 播放按钮 */}
        <View className={styles.playButton} onClick={handlePlay}>
          <View className={styles.playIcon} />
        </View>
        
        {/* 时长 */}
        <Text className={styles.duration}>
          {formatTime(video.duration)}
        </Text>
        
        {/* 覆盖层 */}
        <View className={styles.overlay} />
      </View>
      
      {/* 视频内容 */}
      <View className={styles.videoContent}>
        <View>
          {/* 标题 */}
          <Text className={styles.videoTitle}>
            {video.title}
          </Text>
          
          {/* 元信息 */}
          <View className={styles.videoMeta}>
            <View className={styles.author}>
              <Image 
                className={styles.avatar}
                src={video.author.avatar}
                mode='aspectFill'
              />
              <Text className={styles.name}>
                {video.author.name}
              </Text>
            </View>
            
            <View className={styles.stats}>
              <View className={styles.stat}>
                <Text className={styles.value}>
                  {formatNumber(video.views)}
                </Text>
              </View>
              <View className={styles.stat}>
                <Text className={styles.value}>
                  {formatDate(video.createdAt)}
                </Text>
              </View>
            </View>
          </View>
          
          {/* 描述 */}
          <Text className={styles.videoDescription}>
            {video.description}
          </Text>
          
          {/* 标签 */}
          {showTags && video.tags.length > 0 && (
            <View className={styles.videoTags}>
              {video.tags.slice(0, 3).map((tag, index) => (
                <Text 
                  key={index}
                  className={styles.tag}
                  onClick={(e) => {
                    e.stopPropagation();
                    Taro.navigateTo({
                      url: `/pages/search/index?keyword=${encodeURIComponent(tag)}`
                    });
                  }}
                >
                  {tag}
                </Text>
              ))}
            </View>
          )}
          
          {/* 分类 */}
          {showCategory && (
            <Text 
              className={styles.videoCategory}
              onClick={(e) => {
                e.stopPropagation();
                Taro.navigateTo({
                  url: `/pages/category-detail/index?category=${encodeURIComponent(video.category)}`
                });
              }}
            >
              {video.category}
            </Text>
          )}
        </View>
        
        {/* 操作按钮 */}
        {showActions && (
          <View className={styles.videoActions}>
            <View 
              className={`${styles.actionButton} like ${isLiked ? 'active' : ''}`}
              onClick={handleLike}
            >
              <Text className={styles.text}>
                {formatNumber(video.likes)}
              </Text>
            </View>
            
            <View 
              className={`${styles.actionButton} favorite ${isFavorited ? 'active' : ''}`}
              onClick={handleFavorite}
            >
              <Text className={styles.text}>
                {formatNumber(video.favorites)}
              </Text>
            </View>
            
            <View 
              className={`${styles.actionButton} share`}
              onClick={handleShare}
            >
              <Text className={styles.text}>
                分享
              </Text>
            </View>
          </View>
        )}
      </View>
    </View>
  );
};

export default VideoCard;