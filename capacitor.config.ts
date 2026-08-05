import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.example.player',
  appName: '视频播放器',
  webDir: 'dist',
  server: {
    androidScheme: 'https'
  }
};

export default config;
