// 应用常量定义

// 应用配置
export const APP_CONFIG = {
  NAME: '视频播放器',
  VERSION: '1.0.0',
  DEBUG: process.env.NODE_ENV === 'development',
  
  // API配置
  API_BASE_URL: process.env.API_BASE_URL || 'https://api.example.com',
  UPLOAD_URL: process.env.UPLOAD_URL || 'https://upload.example.com',
  CDN_URL: process.env.CDN_URL || 'https://cdn.example.com',
  
  // 文件配置
  MAX_FILE_SIZE: 500 * 1024 * 1024, // 500MB
  ALLOWED_FILE_TYPES: [
    'video/mp4',
    'video/avi',
    'video/mov',
    'video/wmv',
    'video/flv',
    'video/webm'
  ],
  SUPPORTED_VIDEO_FORMATS: ['.mp4', '.avi', '.mov', '.wmv', '.flv', '.webm'],
  SUPPORTED_IMAGE_FORMATS: ['.jpg', '.jpeg', '.png', '.gif', '.webp'],
  
  // 分页配置
  DEFAULT_PAGE_SIZE: 10,
  MAX_PAGE_SIZE: 100,
  PAGE_SIZE_OPTIONS: [10, 20, 50, 100],
  
  // 缓存配置
  CACHE_EXPIRE_TIME: 30 * 60 * 1000, // 30分钟
  CACHE_KEY_PREFIX: 'video_player_',
  
  // 上传配置
  UPLOAD_CHUNK_SIZE: 2 * 1024 * 1024, // 2MB
  MAX_RETRY_TIMES: 3,
  UPLOAD_TIMEOUT: 30 * 1000, // 30秒
};

// 视频播放器配置
export const PLAYER_CONFIG = {
  AUTO_PLAY: true,
  AUTO_NEXT: true,
  AUTO_FULLSCREEN: false,
  SHOW_CONTROLS: true,
  CONTROLS_TIMEOUT: 3000, // 3秒后隐藏控件
  VOLUME: 1.0,
  PLAYBACK_RATE: [0.5, 0.75, 1.0, 1.25, 1.5, 2.0],
  DEFAULT_PLAYBACK_RATE: 1.0,
  QUALITY_OPTIONS: [
    { label: '自动', value: 'auto' },
    { label: '4K', value: '4k' },
    { label: '1080P', value: '1080p' },
    { label: '720P', value: '720p' },
    { label: '480P', value: '480p' }
  ],
  DEFAULT_QUALITY: 'auto',
  
  // 全屏配置
  FULLSCREEN_TYPES: ['browser', 'system'],
  DEFAULT_FULLSCREEN_TYPE: 'system',
  
  // 进度条配置
  PROGRESS_BAR_HEIGHT: 4,
  BUFFERED_BAR_HEIGHT: 2,
  LOADED_BAR_COLOR: '#ffffff',
  BUFFERED_BAR_COLOR: '#666666',
  PROGRESS_BAR_COLOR: '#FE2C55',
  
  // 控件配置
  CONTROL_BAR_HEIGHT: 60,
  SEEK_BAR_HEIGHT: 30,
  VOLUME_BAR_HEIGHT: 80,
  VOLUME_BAR_WIDTH: 6,
  
  // 字幕配置
  SUBTITLE_SIZE: 16,
  SUBTITLE_COLOR: '#ffffff',
  SUBTITLE_BG_COLOR: 'rgba(0, 0, 0, 0.7)',
  SUBTITLE_FONT_FAMILY: 'sans-serif',
};

// 网络配置
export const NETWORK_CONFIG = {
  TIMEOUT: 10000, // 10秒
  RETRY_DELAY: 1000, // 1秒
  MAX_RETRY: 3,
  OFFLINE_RETRY_DELAY: 5000, // 5秒
  
  // 网络状态
  NETWORK_TYPES: ['unknown', 'ethernet', 'wifi', '2g', '3g', '4g', '5g'],
  MIN_NETWORK_SPEED: 500, // KB/s
};

// 主题配置
export const THEME_CONFIG = {
  // 主题模式
  MODES: ['light', 'dark', 'auto'],
  DEFAULT_MODE: 'dark',
  
  // 主题色
  PRIMARY_COLOR: '#FE2C55',
  PRIMARY_LIGHT: '#FF4458',
  PRIMARY_DARK: '#DC1F3F',
  
  // 背景色
  BACKGROUND_COLOR: '#000000',
  CARD_BACKGROUND: '#1A1A1A',
  HOVER_BACKGROUND: '#2A2A2A',
  
  // 文本色
  TEXT_PRIMARY: '#FFFFFF',
  TEXT_SECONDARY: '#B3B3B3',
  TEXT_TERTIARY: '#808080',
  TEXT_DISABLED: '#4A4A4A',
  
  // 边框色
  BORDER_COLOR: '#333333',
  DIVIDER_COLOR: '#2A2A2A',
  
  // 阴影
  SHADOWS: {
    CARD: '0 2rpx 12rpx rgba(0, 0, 0, 0.3)',
    FLOAT: '0 4rpx 16rpx rgba(0, 0, 0, 0.4)',
    POPUP: '0 8rpx 32rpx rgba(0, 0, 0, 0.5)',
  },
  
  // 圆角
  RADII: {
    XS: 4,
    SM: 8,
    MD: 12,
    LG: 16,
    XL: 20,
    BUTTON: 48,
    ROUND: 999,
  },
  
  // 间距
  SPACING: {
    XS: 8,
    SM: 16,
    MD: 24,
    LG: 32,
    XL: 48,
  },
  
  // 字体大小
  FONTS: {
    XS: 22,
    SM: 24,
    MD: 28,
    LG: 32,
    XL: 36,
    XXL: 40,
  },
  
  // 按钮高度
  BUTTON_HEIGHTS: {
    SM: 64,
    MD: 80,
    LG: 96,
  },
};

// 动画配置
export const ANIMATION_CONFIG = {
  DURATION: {
    FAST: 150,
    NORMAL: 250,
    SLOW: 350,
  },
  
  EASING: {
    LINEAR: 'linear',
    EASE: 'ease',
    EASE_IN: 'ease-in',
    EASE_OUT: 'ease-out',
    EASE_IN_OUT: 'ease-in-out',
  },
  
  // 动画类型
  TYPES: {
    FADE: 'fade',
    SLIDE: 'slide',
    SCALE: 'scale',
    FLIP: 'flip',
    BOUNCE: 'bounce',
  },
};

// 存储配置
export const STORAGE_CONFIG = {
  // 本地存储键名
  KEYS: {
    USER_TOKEN: 'user_token',
    USER_INFO: 'user_info',
    USER_SETTINGS: 'user_settings',
    SEARCH_HISTORY: 'search_history',
    FAVORITES: 'favorites',
    PLAY_HISTORY: 'play_history',
    CACHE: 'cache',
    THEME: 'theme',
    LANGUAGE: 'language',
  },
  
  // 存储类型
  TYPES: {
    LOCAL: 'localStorage',
    SESSION: 'sessionStorage',
    MEMORY: 'memory',
  },
  
  // 过期时间（毫秒）
  EXPIRE: {
    TOKEN: 7 * 24 * 60 * 60 * 1000, // 7天
    USER_INFO: 30 * 24 * 60 * 60 * 1000, // 30天
    SEARCH_HISTORY: 30 * 24 * 60 * 60 * 1000, // 30天
    FAVORITES: 90 * 24 * 60 * 60 * 1000, // 90天
    CACHE: 24 * 60 * 60 * 1000, // 24小时
  },
};

// 事件配置
export const EVENT_CONFIG = {
  // 事件类型
  TYPES: {
    VIDEO: {
      PLAY: 'video_play',
      PAUSE: 'video_pause',
      END: 'video_end',
      PROGRESS: 'video_progress',
      SEEK: 'video_seek',
      VOLUME_CHANGE: 'volume_change',
      QUALITY_CHANGE: 'quality_change',
      FULLSCREEN_CHANGE: 'fullscreen_change',
      ERROR: 'video_error',
    },
    
    USER: {
      LOGIN: 'user_login',
      LOGOUT: 'user_logout',
      REGISTER: 'user_register',
      PROFILE_UPDATE: 'profile_update',
      SETTINGS_UPDATE: 'settings_update',
    },
    
    UI: {
      SCROLL: 'ui_scroll',
      RESIZE: 'ui_resize',
      CLICK: 'ui_click',
      TOUCH_START: 'ui_touch_start',
      TOUCH_END: 'ui_touch_end',
    },
    
    ANALYTICS: {
      PAGE_VIEW: 'analytics_page_view',
      EVENT: 'analytics_event',
      ERROR: 'analytics_error',
    },
  },
  
  // 事件优先级
  PRIORITY: {
    HIGH: 3,
    MEDIUM: 2,
    LOW: 1,
  },
  
  // 事件最大监听数量
  MAX_LISTENERS: 100,
};

// 错误配置
export const ERROR_CONFIG = {
  // 错误码
  CODES: {
    SUCCESS: 0,
    NETWORK_ERROR: 1001,
    SERVER_ERROR: 1002,
    AUTH_ERROR: 1003,
    VALIDATION_ERROR: 1004,
    NOT_FOUND: 1005,
    PERMISSION_DENIED: 1006,
    TIMEOUT: 1007,
    UNKNOWN: 1099,
  },
  
  // 错误消息
  MESSAGES: {
    NETWORK_ERROR: '网络连接失败',
    SERVER_ERROR: '服务器错误',
    AUTH_ERROR: '认证失败',
    VALIDATION_ERROR: '数据验证失败',
    NOT_FOUND: '资源不存在',
    PERMISSION_DENIED: '权限不足',
    TIMEOUT: '请求超时',
    UNKNOWN: '未知错误',
  },
  
  // 重试策略
  RETRY: {
    MAX_TIMES: 3,
    DELAY: 1000,
    BACKOFF: 2,
  },
};

// 日志配置
export const LOG_CONFIG = {
  // 日志级别
  LEVELS: {
    ERROR: 0,
    WARN: 1,
    INFO: 2,
    DEBUG: 3,
  },
  
  // 日志类型
  TYPES: {
    NETWORK: 'network',
    PLAYER: 'player',
    USER: 'user',
    SYSTEM: 'system',
    ANALYTICS: 'analytics',
  },
  
  // 日志格式
  FORMAT: {
    TIMESTAMP: 'YYYY-MM-DD HH:mm:ss',
    MESSAGE: '[{timestamp}] [{level}] [{type}] {message}',
  },
  
  // 日志存储
  STORAGE: {
    MAX_SIZE: 10 * 1024 * 1024, // 10MB
    MAX_FILES: 5,
    RETENTION_DAYS: 30,
  },
};