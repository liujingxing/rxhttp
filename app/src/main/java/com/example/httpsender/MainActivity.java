package com.example.httpsender;

import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.databinding.DataBindingUtil;
import androidx.fragment.app.Fragment;

import com.example.httpsender.adapter.FragmentPageAdapter;
import com.example.httpsender.databinding.MainActivityBinding;
import com.example.httpsender.fragment.AwaitFragment;
import com.example.httpsender.fragment.FlowFragment;
import com.example.httpsender.fragment.MultiDownloadFragment;
import com.example.httpsender.fragment.RxJavaFragment;
import com.example.httpsender.view.ScaleTransitionPagerTitleView;

import net.lucode.hackware.magicindicator.MagicIndicator;
import net.lucode.hackware.magicindicator.ViewPagerHelper;
import net.lucode.hackware.magicindicator.buildins.UIUtil;
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator;
import net.lucode.hackware.magicindicator.buildins.commonnavigator.abs.CommonNavigatorAdapter;
import net.lucode.hackware.magicindicator.buildins.commonnavigator.abs.IPagerIndicator;
import net.lucode.hackware.magicindicator.buildins.commonnavigator.abs.IPagerTitleView;
import net.lucode.hackware.magicindicator.buildins.commonnavigator.indicators.LinePagerIndicator;
import net.lucode.hackware.magicindicator.buildins.commonnavigator.titles.SimplePagerTitleView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private MainActivityBinding mBinding;

    private final List<String> mDataList = new ArrayList<>();

    // 配置系统栏边距并绑定四个示例页面。
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        mBinding = DataBindingUtil.setContentView(this, R.layout.main_activity);
        ViewCompat.setOnApplyWindowInsetsListener(mBinding.getRoot(), new OnApplyWindowInsetsListener() {
            // 按系统栏占用区域调整布局。
            @NonNull
            @Override
            public WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                mBinding.magicIndicator.setPadding(0, systemBars.top, 0, 0);
                LayoutParams layoutParams = mBinding.magicIndicator.getLayoutParams();
                layoutParams.height = (int) (getResources().getDisplayMetrics().density * 50 + systemBars.top);
                mBinding.magicIndicator.setLayoutParams(layoutParams);
                return insets;
            }
        });
        mBinding.viewPager.setOffscreenPageLimit(4);
        mDataList.add("RxJava");
        mDataList.add("Await");
        mDataList.add("Flow");
        mDataList.add("Multi Download");
        List<Fragment> fragments = new ArrayList<>();
        fragments.add(new RxJavaFragment());
        fragments.add(new AwaitFragment());
        fragments.add(new FlowFragment());
        fragments.add(new MultiDownloadFragment());
        mBinding.viewPager.setAdapter(new FragmentPageAdapter(getSupportFragmentManager(), fragments, mDataList));
        initMagicIndicator();
    }

    // 关联分页器和页面指示器。
    public void initMagicIndicator() {
        MagicIndicator magicIndicator = mBinding.magicIndicator;
        CommonNavigator commonNavigator = new CommonNavigator(this);
        commonNavigator.setAdapter(new CommonNavigatorAdapter() {
            // 返回可显示的页面数量。
            @Override
            public int getCount() {
                // 尚未加载数据时避免访问列表。
                return mDataList == null ? 0 : mDataList.size();
            }

            // 为指定页面创建标题视图。
            @Override
            public IPagerTitleView getTitleView(Context context, final int index) {
                SimplePagerTitleView simplePagerTitleView = new ScaleTransitionPagerTitleView(context);
                simplePagerTitleView.setPadding(dp2px(5), 0, 0, 0);
                simplePagerTitleView.setText(mDataList.get(index));
                simplePagerTitleView.setTextSize(18);
                simplePagerTitleView.setNormalColor(Color.parseColor("#c8e6c9"));
                simplePagerTitleView.setSelectedColor(Color.WHITE);
                simplePagerTitleView.setOnClickListener(v -> mBinding.viewPager.setCurrentItem(index));
                return simplePagerTitleView;
            }

            // 构建随页面移动的指示器。
            @Override
            public IPagerIndicator getIndicator(Context context) {
                LinePagerIndicator indicator = new LinePagerIndicator(context);
                indicator.setMode(LinePagerIndicator.MODE_EXACTLY);
                indicator.setLineHeight(UIUtil.dip2px(context, 3));
                indicator.setLineWidth(UIUtil.dip2px(context, 30));
                indicator.setRoundRadius(UIUtil.dip2px(context, 3));
                indicator.setStartInterpolator(new AccelerateInterpolator());
                indicator.setYOffset(dp2px(3));
                indicator.setEndInterpolator(new DecelerateInterpolator(2.0f));
                indicator.setColors(Color.WHITE);
                return indicator;
            }
        });
        magicIndicator.setNavigator(commonNavigator);
        ViewPagerHelper.bind(magicIndicator, mBinding.viewPager);
    }

    // 按屏幕密度换算像素。
    private int dp2px(double dpValue) {
        float density = getResources().getDisplayMetrics().density;
        return (int) (dpValue * density + 0.5);
    }

}
