<template>
  <div class="login-shell">
    <div class="login-card">
      <h1>Sign In</h1>
      <p>Login form will render here.</p>
      <el-form label-position="top">
        <el-form-item label="Username">
          <el-input placeholder="admin" />
        </el-form-item>
        <el-form-item label="Password">
          <el-input type="password" placeholder="admin123" show-password />
        </el-form-item>
        <el-button type="primary" size="large">Continue</el-button>
      </el-form>
    </div>
  </div>
</template>
