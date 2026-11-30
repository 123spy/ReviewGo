<template>
  <div class="app-logo">
    <div class="app-logo__mark">Q</div>
    <div>
      <div class="app-logo__title">去哪评</div>
      <div class="app-logo__subtitle">挑店 领券 省钱</div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.app-logo {
  display: inline-flex;
  align-items: center;
  gap: 12px;
}

.app-logo__mark {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 14px;
  background: linear-gradient(135deg, #2e90ff 0%, #ff8a48 100%);
  color: #fff;
  font-weight: 800;
  font-size: 20px;
  box-shadow: 0 18px 32px rgba(46, 144, 255, 0.22);
}

.app-logo__title {
  color: #1d1f26;
  font-weight: 800;
  font-size: 18px;
  line-height: 1;
}

.app-logo__subtitle {
  margin-top: 5px;
  color: #8f7264;
  font-size: 12px;
  line-height: 1;
}
</style>
