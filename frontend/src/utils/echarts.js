import * as echarts from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { LineChart, BarChart, PieChart, TreemapChart, GraphChart, HeatmapChart } from 'echarts/charts'
import { TitleComponent, TooltipComponent, LegendComponent, GridComponent, DataZoomComponent, VisualMapComponent, ToolboxComponent } from 'echarts/components'

echarts.use([
  CanvasRenderer, LineChart, BarChart, PieChart, TreemapChart, GraphChart, HeatmapChart,
  TitleComponent, TooltipComponent, LegendComponent, GridComponent, DataZoomComponent, VisualMapComponent, ToolboxComponent
])

export default echarts
