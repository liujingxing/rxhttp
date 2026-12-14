package com.example.httpsender;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.httpsender.DownloadMultiAdapter.MyViewHolder;
import com.example.httpsender.entity.DownloadTask;
import com.example.httpsender.vm.MultiTaskDownloader;

import java.text.DecimalFormat;
import java.util.List;
import java.util.Locale;

/**
 * User: ljx
 * Date: 2019-06-07
 * Time: 11:10
 */
public class DownloadMultiAdapter extends RecyclerView.Adapter<MyViewHolder> {

    private OnItemClickListener<DownloadTask> mOnItemClickListener;

    private List<DownloadTask> mDownloadTasks;

    // 保存列表使用的下载任务集合。
    public DownloadMultiAdapter(List<DownloadTask> downloadTasks) {
        mDownloadTasks = downloadTasks;
    }

    // 创建下载行并绑定布局。
    @NonNull
    @Override
    public MyViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        View view = LayoutInflater.from(viewGroup.getContext()).inflate(R.layout.download_multi_adapter, viewGroup, false);
        return new MyViewHolder(view);
    }

    // 根据任务状态刷新按钮、进度和速度。
    @SuppressLint("DefaultLocale")
    @Override
    public void onBindViewHolder(@NonNull MyViewHolder viewHolder, int i) {
        DownloadTask data = mDownloadTasks.get(i);
        viewHolder.progressBar.setProgress((int) (data.getProgress()*100));
        viewHolder.tvProgress.setText(String.format("%.1f%%", data.getProgress() * 100));
        viewHolder.btPause.setOnClickListener(v -> {
            mOnItemClickListener.onItemClick(v, data, i);
        });
        String currentSize = new DecimalFormat("0.0").format(data.getCurrentSize() * 1.0f / 1024 / 1024);
        String totalSize = new DecimalFormat("0.0").format(data.getTotalSize() * 1.0f / 1024 / 1024);
        viewHolder.tvSize.setText(String.format("%sM/%sM", currentSize, totalSize));

        int state = data.getState();
        // 待启动时显示下载入口。
        if (state == MultiTaskDownloader.IDLE) {
            viewHolder.tvWaiting.setText("未开始");
            viewHolder.btPause.setText("开始");
        // 排队时允许移出等待队列。
        } else if (state == MultiTaskDownloader.WAITING) {
            viewHolder.tvWaiting.setText("等待中..");
            viewHolder.btPause.setText("取消");
        // 下载中刷新进度和速度。
        } else if (state == MultiTaskDownloader.DOWNLOADING) {
            viewHolder.tvWaiting.setText(getSpeed(data.getSpeed()));
            long remainingTime = data.getRemainingTime();
            // 仅展示有效的剩余时间。
            if (remainingTime > 0) {
                viewHolder.tvWaiting.append(" 预估还需" + getRemainingTime(remainingTime));
            }
            viewHolder.btPause.setText("暂停");
        // 暂停后允许续传。
        } else if (state == MultiTaskDownloader.PAUSED) {
            viewHolder.tvWaiting.setText("已暂停");
            viewHolder.btPause.setText("继续下载");
        // 完成后显示最终状态。
        } else if (state == MultiTaskDownloader.COMPLETED) {
            viewHolder.tvWaiting.setText("已完成");
            viewHolder.btPause.setText("已完成");
        // 失败后提供重试入口。
        } else if (state == MultiTaskDownloader.FAIL) {
            viewHolder.tvWaiting.setText("下载失败");
            viewHolder.btPause.setText("重新下载");
        // 取消后允许重新下载。
        } else if (state == MultiTaskDownloader.CANCEL) {
            viewHolder.tvWaiting.setText("已取消");
            viewHolder.btPause.setText("继续下载");
        }
    }

    // 返回传输速度。
    private String getSpeed(long speed) {
        float kb = speed * 1.0f / 1024;
        // 高速时改用兆字节展示。
        if (kb > 1000) {
            return String.format(Locale.getDefault(), "%.2fMB/s", kb / 1024);
        } else {
            return ((int) kb) + "KB/s";
        }
    }

    // 返回预计剩余时间。
    private String getRemainingTime(long time) {
        // 短时长直接显示秒数。
        if (time < 300) {
            return time + "秒";
        } else {
            long minute = time / 60;
            // 不足一分钟的部分向上取整。
            if (time % 60 > 0) minute++;
            return minute + "分";
        }
    }

    // 返回下载列表的行数。
    @Override
    public int getItemCount() {
        return mDownloadTasks.size();
    }

    // 提供列表项标识。
    @Override
    public long getItemId(int position) {
        return mDownloadTasks.get(position).hashCode();
    }

    static class MyViewHolder extends RecyclerView.ViewHolder {

        ProgressBar progressBar;
        TextView tvProgress;
        TextView tvSize;
        Button btPause;
        TextView tvWaiting;


        // 缓存下载行的控件引用。
        MyViewHolder(@NonNull View itemView) {
            super(itemView);
            tvWaiting = itemView.findViewById(R.id.tv_waiting);
            tvProgress = itemView.findViewById(R.id.tv_progress);
            tvSize = itemView.findViewById(R.id.tv_size);
            progressBar = itemView.findViewById(R.id.progress_bar);
            btPause = itemView.findViewById(R.id.bt_pause);
        }
    }


    // 注册下载行点击回调。
    public void setOnItemClickListener(OnItemClickListener<DownloadTask> onItemClickListener) {
        mOnItemClickListener = onItemClickListener;
    }

    public interface OnItemClickListener<T> {
        // 处理选中行的下载操作。
        void onItemClick(View view, T data, int position);
    }
}
