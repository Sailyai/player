import React from 'react';
import { View, Text, Button } from '@tarojs/components';
import Taro from '@tarojs/taro';
import styles from './index.module.scss';

interface LoadingProps {
  type?: 'spinner' | 'skeleton' | 'card-skeleton';
  size?: 'small' | 'medium' | 'large';
  text?: string;
  loading?: boolean;
  error?: string | null;
  empty?: string;
  onRetry?: () => void;
  onRefresh?: () => void;
  style?: React.CSSProperties;
  className?: string;
}

const Loading: React.FC<LoadingProps> = ({
  type = 'spinner',
  size = 'medium',
  text = '加载中...',
  loading = false,
  error = null,
  empty = '暂无数据',
  onRetry,
  onRefresh,
  style,
  className
}) => {
  // 加载状态
  if (loading) {
    switch (type) {
      case 'skeleton':
        return <SkeletonLoading size={size} />;
      case 'card-skeleton':
        return <CardSkeletonLoading />;
      default:
        return (
          <View 
            className={`${styles.loadingContainer} ${styles[size]} ${className}`}
            style={style}
          >
            <View className={styles.loadingSpinner} />
            <Text className={styles.loadingText}>{text}</Text>
          </View>
        );
    }
  }

  // 错误状态
  if (error) {
    return (
      <View 
        className={`${styles.errorContainer} ${className}`}
        style={style}
      >
        <Text className={styles.errorIcon}>❌</Text>
        <Text className={styles.errorText}>{error}</Text>
        {onRetry && (
          <Button 
            className={styles.errorButton}
            onClick={onRetry}
          >
            重试
          </Button>
        )}
      </View>
    );
  }

  // 空状态
  if (!loading && !error) {
    return (
      <View 
        className={`${styles.emptyContainer} ${className}`}
        style={style}
      >
        <Text className={styles.emptyIcon}>📹</Text>
        <Text className={styles.emptyText}>{empty}</Text>
        {onRefresh && (
          <Button 
            className={styles.emptyButton}
            onClick={onRefresh}
          >
            刷新
          </Button>
        )}
      </View>
    );
  }

  return null;
};

// 骨架屏加载
const SkeletonLoading: React.FC<{ size: 'small' | 'medium' | 'large' }> = ({ size }) => {
  return (
    <View className={styles.skeletonContainer}>
      {Array.from({ length: size === 'small' ? 2 : size === 'medium' ? 4 : 6 }).map((_, index) => (
        <View key={index} className={styles.skeletonItem}>
          <View className={styles.skeletonAvatar} />
          <View className={`${styles.skeletonLine} ${styles.long}`} />
          <View className={`${styles.skeletonLine} ${styles.medium}`} />
          <View className={`${styles.skeletonLine} ${styles.short}`} />
          <View className={styles.skeletonMeta}>
            <View className={styles.skeletonMetaItem} />
            <View className={styles.skeletonMetaItem} />
          </View>
        </View>
      ))}
    </View>
  );
};

// 卡片骨架屏加载
const CardSkeletonLoading: React.FC = () => {
  return (
    <View className={styles.skeletonContainer}>
      {Array.from({ length: 3 }).map((_, index) => (
        <View key={index} className={styles.skeletonCard}>
          <View className={styles.skeletonCover} />
          <View className={styles.skeletonContent}>
            <View className={styles.skeletonTitle} />
            <View className={styles.skeletonMeta}>
              <View className={styles.skeletonMetaItem} />
              <View className={styles.skeletonMetaItem} />
            </View>
            <View className={`${styles.skeletonLine} ${styles.medium}`} />
            <View className={styles.skeletonActions}>
              <View className={styles.skeletonAction} />
              <View className={styles.skeletonAction} />
              <View className={styles.skeletonAction} />
            </View>
          </View>
        </View>
      ))}
    </View>
  );
};

// 预加载组件
export const withLoading = <P extends object>(
  Component: React.ComponentType<P>,
  loadingProps: Partial<LoadingProps> = {}
) => {
  return (props: P & LoadingProps) => {
    const { loading, error, ...componentProps } = props;
    
    return (
      <Loading
        loading={loading}
        error={error}
        {...loadingProps}
      >
        <Component {...componentProps as P} />
      </Loading>
    );
  };
};

// 分页加载组件
export const InfiniteLoading: React.FC<{
  loading: boolean;
  hasMore: boolean;
  error?: string | null;
  onLoadMore: () => void;
  loadingText?: string;
  errorText?: string;
  noMoreText?: string;
}> = ({
  loading,
  hasMore,
  error,
  onLoadMore,
  loadingText = '加载中...',
  errorText = '加载失败',
  noMoreText = '没有更多了'
}) => {
  if (error) {
    return (
      <View className={styles.errorContainer}>
        <Text className={styles.errorText}>{errorText}</Text>
        <Button 
          className={styles.errorButton}
          onClick={onLoadMore}
        >
          重试
        </Button>
      </View>
    );
  }

  if (!hasMore) {
    return (
      <View className={styles.loadingContainer}>
        <Text className={styles.loadingText}>{noMoreText}</Text>
      </View>
    );
  }

  return (
    <View className={styles.loadingContainer}>
      <View className={styles.loadingSpinner} />
      <Text className={styles.loadingText}>{loadingText}</Text>
    </View>
  );
};

export default Loading;