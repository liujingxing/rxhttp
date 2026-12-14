package com.example.httpsender;

import android.os.Build;
import android.view.MenuItem;
import android.view.ViewGroup;

import androidx.annotation.LayoutRes;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.databinding.DataBindingUtil;
import androidx.databinding.ViewDataBinding;


/**
 * 需要ToolBar的activity都必须继承本类
 */
public abstract class ToolBarActivity extends AppCompatActivity {

    protected Toolbar toolbar;
    protected ActionBar actionBar;
    private ViewGroup mContainer;

    // 创建布局的数据绑定对象。
    public <T extends ViewDataBinding> T bindingInflate(@LayoutRes int layoutResID) {
        initView();
        return DataBindingUtil.inflate(getLayoutInflater(), layoutResID, mContainer, true);
    }

    // 将页面布局安装到内容区域。
    @Override
    public void setContentView(@LayoutRes int layoutResID) {
        initView();
        getLayoutInflater().inflate(layoutResID, mContainer, true);
    }

    // 初始化页面控件和监听器。
    private void initView() {
        super.setContentView(R.layout.toolbar_activity);
        mContainer = findViewById(R.id.container);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        actionBar = getSupportActionBar();
        // 安装操作栏后才能配置导航。
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
        }
    }

    // 处理工具栏菜单和返回操作。
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int itemId = item.getItemId();
        // 拦截工具栏返回事件。
        if (itemId == android.R.id.home) {
            boolean popSuccess = getSupportFragmentManager().popBackStackImmediate();
            // 根据回退栈处理结果决定是否退出。
            if (popSuccess) return true;
            finish();
        }
        return super.onOptionsItemSelected(item);
    }

    // 更新工具栏颜色。
    public void setToolbarColor(int color) {
        toolbar.setBackgroundColor(color);
        // 仅在支持的系统版本调整状态栏。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            getWindow().setStatusBarColor(color);
        }
    }

    // 更新标题文本。
    @Override
    public void setTitle(CharSequence title) {
        super.setTitle(title);
        // 没有工具栏时跳过样式设置。
        if (toolbar == null) return;
        toolbar.setTitle(title);
    }

    // 更新标题文本。
    @Override
    public void setTitle(int titleId) {
        super.setTitle(titleId);
        // 没有工具栏时跳过样式设置。
        if (toolbar == null) return;
        toolbar.setTitle(titleId);
    }

    // 按屏幕密度换算像素。
    protected int dp2px(float dpValue) {
        final float scale = getResources().getDisplayMetrics().density;
        return (int) (dpValue * scale + 0.5f);
    }
}
