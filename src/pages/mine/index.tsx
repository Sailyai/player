import React, { useState, useEffect } from 'react';
import { View, Text, Image } from '@tarojs/components';
import Taro from '@tarojs/taro';
import { useUserStore } from '@/store/user-store';
import { mockUser } from '@/data/user';
import styles from './index.module.scss';

const MinePage: React.FC = () => {
  const [showEditModal, setShowEditModal] = useState(false);
  const [editForm, setEditForm] = useState({
    nickname: '',
    bio: '',
    email: '',
    phone: '',
    location: ''
  });
  
  const { user, loading, error, fetchUser, updateUser } = useUserStore();

  // 初始化用户数据
  useEffect(() => {
    loadUserInfo();
  }, []);

  // 加载用户信息
  const loadUserInfo = async () => {
    try {
      await fetchUser();
    } catch (error) {
      console.error('加载用户信息失败:', error);
    }
  };

  // 处理编辑资料
  const handleEditProfile = () => {
    if (user) {
      setEditForm({
        nickname: user.nickname,
        bio: user.bio,
        email: user.email || '',
        phone: user.phone || '',
        location: user.location || ''
      });
      setShowEditModal(true);
    }
  };

  // 处理表单变化
  const handleFormChange = (field: string, value: string) => {
    setEditForm(prev => ({
      ...prev,
      [field]: value
    }));
  };

  // 保存资料
  const handleSaveProfile = async () => {
    try {
      await updateUser({
        nickname: editForm.nickname,
        bio: editForm.bio,
        email: editForm.email,
        phone: editForm.phone,
        location: editForm.location
      });
      
      setShowEditModal(false);
      Taro.showToast({
        title: '保存成功',
        icon: 'success'
      });
    } catch (error) {
      Taro.showToast({
        title: '保存失败',
        icon: 'error'
      });
    }
  };

  // 处理菜单点击
  const handleMenuClick = (type: string) => {
    switch (type) {
      case 'history':
        Taro.navigateTo({
          url: '/pages/history/index'
        });
        break;
      case 'settings':
        Taro.navigateTo({
          url: '/pages/settings/index'
        });
        break;
      case 'about':
        Taro.navigateTo({
          url: '/pages/about/index'
        });
        break;
      case 'feedback':
        Taro.navigateTo({
          url: '/pages/feedback/index'
        });
        break;
      case 'help':
        Taro.navigateTo({
          url: '/pages/help/index'
        });
        break;
      case 'share':
        Taro.showShareMenu({
          withShareTicket: true,
          menus: ['shareAppMessage', 'shareTimeline']
        });
        break;
    }
  };

  // 处理视频点击
  const handleVideoClick = () => {
    Taro.switchTab({
      url: '/pages/index/index'
    });
  };

  // 处理收藏点击
  const handleFavoritesClick = () => {
    Taro.switchTab({
      url: '/pages/favorites/index'
    });
  };

  // 处理关注点击
  const handleFollowingClick = () => {
    Taro.navigateTo({
      url: '/pages/following/index'
    });
  };

  // 处理粉丝点击
  const handleFollowersClick = () => {
    Taro.navigateTo({
      url: '/pages/followers/index'
    });
  };

  // 格式化统计数据
  const formatStats = (value: number) => {
    if (value >= 10000) {
      return `${(value / 10000).toFixed(1)}万`;
    }
    return value.toString();
  };

  if (loading && !user) {
    return (
      <View className={styles.mineContainer}>
        <View className={styles.loading}>
          <Text>加载中...</Text>
        </View>
      </View>
    );
  }

  if (error && !user) {
    return (
      <View className={styles.mineContainer}>
        <View className={styles.error}>
          <Text>加载失败: {error}</Text>
          <Text onClick={loadUserInfo}>重试</Text>
        </View>
      </View>
    );
  }

  return (
    <View className={styles.mineContainer}>
      {/* 头部 */}
      <View className={styles.mineHeader}>
        <View className={styles.mineContent}>
          {/* 用户头像 */}
          <View className={styles.mineAvatar}>
            <Image 
              className={styles.avatarImage}
              src={user?.avatar || 'https://example.com/avatars/default.jpg'}
              mode='aspectFill'
            />
          </View>
          
          {/* 用户信息 */}
          <View className={styles.mineInfo}>
            <Text className={styles.mineNickname}>
              {user?.nickname || '用户昵称'}
            </Text>
            <Text className={styles.mineBio}>
              {user?.bio || '这个人很懒，什么都没留下'}
            </Text>
          </View>
          
          {/* 统计数据 */}
          <View className={styles.mineStats}>
            <View className={styles.statItem} onClick={handleVideoClick}>
              <Text className={styles.statValue}>
                {formatStats(user?.videosCount || 0)}
              </Text>
              <Text className={styles.statLabel}>作品</Text>
            </View>
            <View className={styles.statItem} onClick={handleFollowingClick}>
              <Text className={styles.statValue}>
                {formatStats(user?.following || 0)}
              </Text>
              <Text className={styles.statLabel}>关注</Text>
            </View>
            <View className={styles.statItem} onClick={handleFollowersClick}>
              <Text className={styles.statValue}>
                {formatStats(user?.followers || 0)}
              </Text>
              <Text className={styles.statLabel}>粉丝</Text>
            </View>
            <View className={styles.statItem} onClick={handleFavoritesClick}>
              <Text className={styles.statValue}>
                {formatStats(user?.favoritesCount || 0)}
              </Text>
              <Text className={styles.statLabel}>收藏</Text>
            </View>
          </View>
          
          {/* 操作按钮 */}
          <View className={styles.mineActions}>
            <button 
              className={styles.actionButton}
              onClick={handleEditProfile}
            >
              编辑资料
            </button>
            <button 
              className={styles.actionButton}
              onClick={() => handleMenuClick('share')}
            >
              分享
            </button>
          </View>
        </View>
      </View>

      {/* 菜单列表 */}
      <View className={styles.mineMenu}>
        {/* 我的内容 */}
        <View className={styles.menuSection}>
          <Text className={styles.menuTitle}>我的内容</Text>
          <View className={styles.menuList}>
            <View 
              className={styles.menuItem}
              onClick={() => handleMenuClick('history')}
            >
              <Text className={styles.menuIcon}>📹</Text>
              <Text className={styles.menuText}>观看历史</Text>
              <Text className={styles.menuArrow}>›</Text>
            </View>
            <View 
              className={styles.menuItem}
              onClick={() => handleMenuClick('downloads')}
            >
              <Text className={styles.menuIcon}>⬇️</Text>
              <Text className={styles.menuText}>下载管理</Text>
              <Text className={styles.menuArrow}>›</Text>
            </View>
            <View 
              className={styles.menuItem}
              onClick={() => handleMenuClick('favorites')}
            >
              <Text className={styles.menuIcon}>⭐</Text>
              <Text className={styles.menuText}>我的收藏</Text>
              <Text className={styles.menuArrow}>›</Text>
            </View>
          </View>
        </View>

        {/* 设置 */}
        <View className={styles.menuSection}>
          <Text className={styles.menuTitle}>设置</Text>
          <View className={styles.menuList}>
            <View 
              className={styles.menuItem}
              onClick={() => handleMenuClick('settings')}
            >
              <Text className={styles.menuIcon}>⚙️</Text>
              <Text className={styles.menuText}>通用设置</Text>
              <Text className={styles.menuArrow}>›</Text>
            </View>
            <View 
              className={styles.menuItem}
              onClick={() => handleMenuClick('privacy')}
            >
              <Text className={styles.menuIcon}>🔒</Text>
              <Text className={styles.menuText}>隐私设置</Text>
              <Text className={styles.menuArrow}>›</Text>
            </View>
            <View 
              className={styles.menuItem}
              onClick={() => handleMenuClick('notification')}
            >
              <Text className={styles.menuIcon}>🔔</Text>
              <Text className={styles.menuText}>通知设置</Text>
              <Text className={styles.menuSwitch}>
                <View className={styles.switch} />
              </Text>
            </View>
          </View>
        </View>

        {/* 帮助 */}
        <View className={styles.menuSection}>
          <Text className={styles.menuTitle}>帮助</Text>
          <View className={styles.menuList}>
            <View 
              className={styles.menuItem}
              onClick={() => handleMenuClick('help')}
            >
              <Text className={styles.menuIcon}>❓</Text>
              <Text className={styles.menuText}>帮助中心</Text>
              <Text className={styles.menuArrow}>›</Text>
            </View>
            <View 
              className={styles.menuItem}
              onClick={() => handleMenuClick('feedback')}
            >
              <Text className={styles.menuIcon}>💬</Text>
              <Text className={styles.menuText}>意见反馈</Text>
              <Text className={styles.menuArrow}>›</Text>
            </View>
            <View 
              className={styles.menuItem}
              onClick={() => handleMenuClick('about')}
            >
              <Text className={styles.menuIcon}>ℹ️</Text>
              <Text className={styles.menuText}>关于我们</Text>
              <Text className={styles.menuBadge}>v1.0.0</Text>
              <Text className={styles.menuArrow}>›</Text>
            </View>
          </View>
        </View>

      </View>

      {/* 版本信息 */}
      <Text className={styles.version}>
        视频播放器 v1.0.0
      </Text>

      {/* 编辑资料弹窗 */}
      {showEditModal && (
        <View 
          className={styles.editModal}
          onClick={() => setShowEditModal(false)}
        >
        <View className={styles.modalContent} onClick={(e) => e.stopPropagation()}>
          <Text className={styles.modalTitle}>编辑资料</Text>
          
          <View className={styles.formItem}>
            <Text className={styles.formLabel}>昵称</Text>
            <input 
              className={styles.formInput}
              value={editForm.nickname}
              onChange={(e) => handleFormChange('nickname', e.detail.value)}
              placeholder="请输入昵称"
            />
          </View>
          
          <View className={styles.formItem}>
            <Text className={styles.formLabel}>个人简介</Text>
            <textarea 
              className={styles.formTextarea}
              value={editForm.bio}
              onChange={(e) => handleFormChange('bio', e.detail.value)}
              placeholder="请输入个人简介"
            />
          </View>
          
          <View className={styles.formItem}>
            <Text className={styles.formLabel}>邮箱</Text>
            <input 
              className={styles.formInput}
              value={editForm.email}
              onChange={(e) => handleFormChange('email', e.detail.value)}
              placeholder="请输入邮箱"
              type="email"
            />
          </View>
          
          <View className={styles.formItem}>
            <Text className={styles.formLabel}>手机号</Text>
            <input 
              className={styles.formInput}
              value={editForm.phone}
              onChange={(e) => handleFormChange('phone', e.detail.value)}
              placeholder="请输入手机号"
              type="number"
            />
          </View>
          
          <View className={styles.formItem}>
            <Text className={styles.formLabel}>所在地</Text>
            <input 
              className={styles.formInput}
              value={editForm.location}
              onChange={(e) => handleFormChange('location', e.detail.value)}
              placeholder="请输入所在地"
            />
          </View>
          
          <View className={styles.modalActions}>
            <button 
              className={`${styles.modalButton} ${styles.modalCancelButton}`}
              onClick={() => setShowEditModal(false)}
            >
              取消
            </button>
            <button 
              className={styles.modalButton}
              onClick={handleSaveProfile}
            >
              保存
            </button>
          </View>
        </View>
        </View>
      )}
    </View>
  );
};

export default MinePage;